package com.amy.sunpalaceartspace.service.impl;

import com.amy.common.core.utils.DateUtils;
import com.amy.sunpalaceartspace.domain.entity.Projects;
import com.amy.sunpalaceartspace.domain.entity.ReservationStock;
import com.amy.sunpalaceartspace.enums.ReservationStockStatus;
import com.amy.sunpalaceartspace.mapper.ReservationStockMapper;
import com.amy.sunpalaceartspace.service.IProjectsService;
import com.amy.sunpalaceartspace.service.IReservationStockService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

import static com.amy.sunpalaceartspace.constant.SpasConstant.RESERVATION_STOCK_KEY_PREFIX;

/**
 * 预约库存 服务层实现（MyBatis-Plus 模式，单表 CRUD）
 *
 * @author fantasyfan
 * @date 2026-09-28
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class ReservationStockServiceImpl extends ServiceImpl<ReservationStockMapper, ReservationStock>
        implements IReservationStockService {
    private final IProjectsService projectsService;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveReservationStock(ReservationStock stock) {
        // 未显式指定状态时默认「正常可预约」；调用方（如放号逻辑）会显式设置 MANUAL_CLOSED 等值
        if (stock.getStatus() == null) {
            stock.setStatus(ReservationStockStatus.AVAILABLE.getCode());
        }
        return save(stock);
    }

    @Override
    public ReservationStock selectByProjectAndTime(Long projectId, Date reservationTime) {
        LambdaQueryWrapper<ReservationStock> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReservationStock::getProjectId, projectId)
                .eq(ReservationStock::getReservationTime, reservationTime)
                .last("LIMIT 1");
        return getOne(wrapper);
    }

    @Override
    public List<ReservationStock> selectStockByIdAndTimeGe(Long projectId, Date minDate) {
        LambdaQueryWrapper<ReservationStock> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ReservationStock::getProjectId, projectId)
                .ge(ReservationStock::getReservationTime, minDate)
                .orderByAsc(ReservationStock::getReservationTime);
        return list(wrapper);
    }

    @Override
    public ReservationStock selectLatestStock(Long projectId, Date minDate) {
        LambdaQueryWrapper<ReservationStock> wrapper = new LambdaQueryWrapper<>();
        // projectId 为空表示不限项目；裸列 + 时间下界，走 idx_reservation_time，不在列上套函数。
        // 倒序 + LIMIT 1 = 直接由索引拿到「最近放号的最后一段」，不需要把一条条库存捞回内存再比较。
        wrapper.eq(projectId != null, ReservationStock::getProjectId, projectId)
                .ge(ReservationStock::getReservationTime, minDate)
                .orderByDesc(ReservationStock::getReservationTime)
                .last("LIMIT 1");
        return getOne(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementReservedCount(Long projectId, Date reservationTime, int reservationUserCount) {
        return baseMapper.incrementReservedCount(projectId, reservationTime, DateUtils.getNowDate(), reservationUserCount) > 0;
    }

    @Override
    public List<ReservationStock> selectAllByStatus(ReservationStockStatus status) {
        LambdaQueryWrapper<ReservationStock> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ReservationStock::getStatus, status.getCode());
        return list(queryWrapper);
    }

    @Override
    public List<ReservationStock> selectAllExcludeStatus(ReservationStockStatus excludeStatus) {
        LambdaQueryWrapper<ReservationStock> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.ne(ReservationStock::getStatus, excludeStatus.getCode());
        return list(queryWrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expirePassedStock() {
        // 截断到分钟：定时任务常在整点后几秒触发（如 10:00:03），不截断的话 10:00 这一段的起点
        // 就「小于当前时间」而被误判为已过期；截断后 10:00 < 10:00 不成立，该段仍可预约
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        int total = 0;

        for (Projects project : projectsService.list()) {
            LocalDateTime boundary = now;
            boolean inclusive = false;

            // 项目配置了当天截止时间（如 11:30）：过了截止点连「截止那一段」一起关，
            // 否则 11:30 之后 11:30-12:00 这一段还会继续开放，与截止时间语义冲突
            LocalTime cutOff = parseCutOffTime(project.getCutOffTime());
            if (cutOff != null && !now.toLocalTime().isBefore(cutOff)) {
                boundary = LocalDate.now().atTime(cutOff);
                inclusive = true;
            }

            LambdaQueryWrapper<ReservationStock> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(ReservationStock::getProjectId, project.getProjectId())
                    .eq(ReservationStock::getStatus, ReservationStockStatus.AVAILABLE.getCode());
            if (inclusive) {
                wrapper.le(ReservationStock::getReservationTime, boundary);
            } else {
                wrapper.lt(ReservationStock::getReservationTime, boundary);
            }
            List<ReservationStock> passed = list(wrapper);
            if (passed.isEmpty()) {
                continue;
            }

            // 先删 Redis 库存 key，再改库：反过来的话「库已置过期、删 key 失败」会让用户仍能约到
            // 已开始的时段（超卖）；先删最坏只是少卖，可人工重放
            List<String> stockKeys = passed.stream()
                    .map(stock -> String.format(RESERVATION_STOCK_KEY_PREFIX, stock.getProjectId(),
                            DateUtils.parseDateToStr(DateUtils.YYYYMMDDHHMM, stock.getReservationTime())))
                    .toList();
            stringRedisTemplate.delete(stockKeys);

            List<Long> ids = passed.stream().map(ReservationStock::getReservationStockId).toList();
            ReservationStock patch = new ReservationStock();
            patch.setStatus(ReservationStockStatus.EXPIRED.getCode());
            patch.setUpdateBy("system");
            patch.setUpdateTime(new Date());
            // 带 status=1 条件，避免把并发中被手动关闭（status=2）的行覆盖掉
            int rows = baseMapper.update(patch, new LambdaUpdateWrapper<ReservationStock>()
                    .in(ReservationStock::getReservationStockId, ids)
                    .eq(ReservationStock::getStatus, ReservationStockStatus.AVAILABLE.getCode()));
            total += rows;
            log.info("expirePassedStock, projectId:{}, boundary:{}, inclusive:{}, redisKeys:{}, expired:{}",
                    project.getProjectId(), boundary, inclusive, stockKeys.size(), rows);
        }

        log.info("expirePassedStock done, now:{}, total expired:{}", now, total);
        return total;
    }

    /** cut_off_time 存的是 "11:30:00" 字符串；为空或格式非法时降级为「不设当天截止时间」 */
    private LocalTime parseCutOffTime(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalTime.parse(text);
        } catch (DateTimeParseException e) {
            log.warn("expirePassedStock skip invalid cut_off_time: {}", text);
            return null;
        }
    }
}
