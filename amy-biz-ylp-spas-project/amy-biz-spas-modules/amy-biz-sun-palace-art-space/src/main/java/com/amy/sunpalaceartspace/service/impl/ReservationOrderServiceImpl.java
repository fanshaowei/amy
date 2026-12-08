package com.amy.sunpalaceartspace.service.impl;

import com.amy.common.core.exception.ServiceException;
import com.amy.common.core.utils.DateUtils;
import com.amy.common.redis.service.RedisService;
import com.amy.common.security.utils.SecurityUtils;
import com.amy.sunpalaceartspace.config.SpasConfig;
import com.amy.sunpalaceartspace.domain.criteria.ReservationOrderStatisticCriteria;
import com.amy.sunpalaceartspace.domain.criteria.ReservationOrderStockScope;
import com.amy.sunpalaceartspace.domain.entity.Projects;
import com.amy.sunpalaceartspace.domain.entity.ReservationOrder;
import com.amy.sunpalaceartspace.domain.entity.ReservationUser;
import com.amy.sunpalaceartspace.domain.req.FollowerReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderManualReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderReq;
import com.amy.sunpalaceartspace.domain.resp.OrderVerifyCodeResp;
import com.amy.sunpalaceartspace.domain.vo.*;
import com.amy.sunpalaceartspace.enums.IdType;
import com.amy.sunpalaceartspace.enums.OrderSource;
import com.amy.sunpalaceartspace.enums.ProjectStatus;
import com.amy.sunpalaceartspace.enums.ReservationOrderStatus;
import com.amy.sunpalaceartspace.mapper.ReservationOrderMapper;
import com.amy.sunpalaceartspace.service.IProjectsService;
import com.amy.sunpalaceartspace.service.IReservationOrderService;
import com.amy.sunpalaceartspace.service.IUserIdentityService;
import com.amy.sunpalaceartspace.utils.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static com.amy.sunpalaceartspace.constant.SpasConstant.RESERVATION_DEFAULT_INTERVAL_SECOND;
import static com.amy.sunpalaceartspace.constant.SpasConstant.RESERVATION_ORDER_VERIFY_CODE;

/**
 * 预约订单 服务层实现（MyBatis-Plus 模式）
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Slf4j
@AllArgsConstructor
@Service
public class ReservationOrderServiceImpl extends ServiceImpl<ReservationOrderMapper, ReservationOrder>
        implements IReservationOrderService {

    private final ReservationUtil reservationUtil;
    private final ObjectMapper objectMapper;
    private final IProjectsService projectsService;
    private final AliIdCheckUtil aliIdCheckUtil;
    private final RedisService redisService;
    private final SpasConfig spasConfig;
    private final IUserIdentityService userIdentityService;

    @Override
    public Long selectReservationUserCount()
    {
        return baseMapper.selectReservationUserCount();
    }

    @Override
    public IPage<ReservationOrderVO> selectReservationOrderList(Page<ReservationOrderVO> page, ReservationOrderReq req)
    {
        ReservationOrder order = convertToEntity(req);
        // 「按日期筛选」：Mapper 用 [当天 00:00:00, 次日 00:00:00) 半开区间，这里保证起点落在当天零点
        order.setReservationTime(DateRangeParamUtils.startOfDay(order.getReservationTime()));
        IPage<ReservationOrderVO> result = baseMapper.selectReservationOrderList(page, order);
        result.getRecords().forEach(vo -> {
            vo.fillReservationStatusName();
            vo.fillOrderSourceName();
            vo.fillCompUsersText();
        });
        return result;
    }

    @Override
    public List<ReservationOrderVO> selectReservationOrderExportList(ReservationOrderReq req)
    {
        ReservationOrder order = convertToEntity(req);
        // 与分页列表保持同一口径：导出同样按「当天」而不是「24 小时内」过滤
        order.setReservationTime(DateRangeParamUtils.startOfDay(order.getReservationTime()));
        List<ReservationOrderVO> list = baseMapper.selectReservationOrderExportList(order);
        list.forEach(vo -> {
            vo.fillReservationStatusName();
            vo.fillOrderSourceName();
            vo.fillCompUsersText();
        });
        return list;
    }

    @Override
    public ReservationOrderVO selectReservationOrderById(Long reservationOrderId)
    {
        ReservationOrderVO vo = baseMapper.selectReservationOrderById(reservationOrderId);
        if (vo != null) {
            vo.fillReservationStatusName();
            vo.fillOrderSourceName();
            vo.fillCompUsersText();
        }
        return vo;
    }

    @Override
    public ReservationOrder selectReservationOrderByNum(String orderNum) {
        LambdaQueryWrapper<ReservationOrder> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ReservationOrder::getReservationNum, orderNum);
        ReservationOrder one = getOne(queryWrapper);
        return one;
    }

    @Override
    public ReservationOrderVO selectReservationOrderVoByNum(String orderNum) {
        ReservationOrderVO vo = baseMapper.selectReservationOrderVoByNum(orderNum);
        if (vo != null) {
            vo.fillReservationStatusName();
            vo.fillOrderSourceName();
            vo.fillCompUsersText();
        }
        return vo;
    }

    @Override
    public long countUserOrders(Long userId, String idNum, List<Integer> statuses, Date since) {
        // 注：del_flag 由 BaseEntity 的 @TableLogic 自动过滤（仅统计未删除订单），无需手动 eq
        return this.count(
                new LambdaQueryWrapper<ReservationOrder>()
                        .and(w -> w.eq(ReservationOrder::getReservationUserId, userId)
                                .or().eq(ReservationOrder::getIdNum, idNum))
                        .in(ReservationOrder::getReservationStatus, statuses)
                        .ge(ReservationOrder::getCreateTime, since)
        );
    }

    @Override
    public ReservationOrder saveReservationOrder(ReservationOrderReq req)
    {
        // 小程序端自助预约是默认入口（包括 MQ 削峰前先落库的「预约中」订单）
        return doSaveReservationOrder(req, OrderSource.MINA);
    }

    /**
     * 内部保存入口：订单来源只由服务端指定，不开放给请求参数，避免外部接口伪造成「后台手动添加」。
     */
    private ReservationOrder doSaveReservationOrder(ReservationOrderReq req, OrderSource orderSource)
    {
        ReservationOrder order = convertToEntity(req);
        if(Strings.isBlank(req.getReservationNum())) {
            order.setReservationNum(reservationUtil.generateReservationNum(order.getReservationTime()));
        }
        order.setOrderSource(orderSource.getCode());
        order.setCreateBy(SecurityUtils.getUsername());
        order.setCreateTime(DateUtils.getNowDate());
        save(order);
        return order;
    }

    @Override
    public boolean updateReservationOrder(ReservationOrderReq req)
    {
        ReservationOrder order = convertToEntity(req);
        order.setUpdateBy(SecurityUtils.getUsername());
        order.setUpdateTime(DateUtils.getNowDate());
        return updateById(order);
    }

    @Override
    public boolean removeReservationOrderByIds(Long[] reservationOrderIds)
    {
        return removeByIds(Arrays.asList(reservationOrderIds));
    }

    @Override
    public List<ReservationOrderStatisticVO> selectReservationOrderStatisticByDate(ReservationOrderStatisticCriteria req)
    {
        return baseMapper.selectReservationOrderStatisticByDate(req);
    }

    @Override
    public List<ReservationOrderStatisticByTimeVO> selectReservationOrderStatisticByTime(ReservationOrderStatisticCriteria criteria)
    {
        return baseMapper.selectReservationOrderStatisticByTime(criteria);
    }

    @Override
    public List<ReservationOrderStatisticByProjectVO> selectReservationOrderStatisticByProject(ReservationOrderStatisticCriteria criteria)
    {
        return baseMapper.selectReservationOrderStatisticByProject(criteria);
    }

    @Override
    public List<ReservationOrderVO> selectReservationOrdersByStockScopes(List<ReservationOrderStockScope> scopes) {
        // Mapper 里的 <foreach> 遇空集合会拼出非法 SQL，这里必须挡住
        if (scopes == null || scopes.isEmpty()) {
            return List.of();
        }
        List<ReservationOrderVO> list = baseMapper.selectReservationOrdersByStockScopes(scopes);
        list.forEach(ReservationOrderVO::fillOrderSourceName);
        return list;
    }

    /**
     * 请求对象转实体（Controller 只负责入参接收，业务转换放 Service）
     */
    private ReservationOrder convertToEntity(ReservationOrderReq req)
    {
        ReservationOrder order = new ReservationOrder();
        order.setReservationOrderId(req.getReservationOrderId());
        order.setReservationNum(req.getReservationNum());
        order.setProjectId(req.getProjectId());
        // 项目名称是查询条件（订单表无此列）：空白串归一成 null，避免拼出 like '%%' 把条件吃掉
        String projectName = req.getProjectName();
        order.setProjectName(projectName == null || projectName.isBlank() ? null : projectName.trim());
        order.setReservationUserId(req.getReservationUserId());
        order.setName(req.getName());
        order.setPhone(req.getPhone());
        order.setIdType(req.getIdType());
        order.setIdNum(req.getIdNum());
        order.setGuestsNum(req.getGuestsNum());
        order.setReservationTime(req.getReservationTime());
        order.setReservationStatus(req.getReservationStatus());
        order.setStatusMsg(req.getStatusMsg());

        // 随行人身份信息：序列化为 JSON 字符串后直接存入 comp_users 列（实体字段类型为 String）
        String compUsersJson = null;
        if(req.getCompUsers() != null && !req.getCompUsers().isEmpty()) {
            try {
                compUsersJson = objectMapper.writeValueAsString(req.getCompUsers());
                order.setCompUsers(compUsersJson);
            } catch (JsonProcessingException e) {
                throw new RuntimeException(e);
            }
        }
        return order;
    }

    @Override
    public IdType verifyManualGenerateOrderReq(ReservationOrderManualReq req) {
        if (req.getProjectId() == null) {
            throw new ServiceException("项目ID不能为空");
        }
        if (Strings.isBlank(req.getName())) {
            throw new ServiceException("姓名不能为空");
        }
        if (Strings.isBlank(req.getPhone())) {
            throw new ServiceException("手机号不能为空");
        }
        if (!PhoneVerifyUtil.isContact(req.getPhone())) {
            throw new ServiceException("联系电话格式不正确");
        }
        if (Strings.isBlank(req.getIdNum())) {
            throw new ServiceException("证件号码不能为空");
        }
        if (req.getReservationTime() == null) {
            throw new ServiceException("预约时间不能为空");
        }

        IdType idType = IdType.deserialize(req.getIdType());
        IdVerifyUtil.verifyOrThrow(idType.getType(), req.getIdNum());

        return idType;
    }

    @Override
    public boolean updateReservationOrderStatus(Long orderId, ReservationOrderStatus status, String statusMsg) {
        ReservationOrder order = getById(orderId);
        if(order == null) {
            throw new ServiceException("订单不存在");
        }
        order.setReservationStatus(status.getStatus());
        order.setStatusMsg(statusMsg);
        // 取消时记录取消时间（仅 CANCELED 状态写入，其余状态流转保持不变）
        if (ReservationOrderStatus.CANCELED.equals(status)) {
            order.setCancelTime(DateUtils.getNowDate());
        }
        order.setUpdateTime(DateUtils.getNowDate());
        order.setUpdateBy(SecurityUtils.getUsername());
        return updateById(order);
    }

    @Override
    public boolean markFailedIfOrdering(Long reservationOrderId, String statusMsg) {
        // 注意：reservation_status 列是 varchar(4)，必须用 String 传值。
        // 传 Integer 会让 MySQL 把列转成数字比较（varchar_col = 4），导致
        // idx_order_del_status_verify 失效退化成全表扫
        String ordering = String.valueOf(ReservationOrderStatus.ORDERING.getStatus());
        String failed = String.valueOf(ReservationOrderStatus.FAILED.getStatus());
        // 条件更新：只有当前仍是「预约中」才改。
        // 若另一执行者已经把订单落成「待核销」，这里必须无动作，否则会把成功订单改成失败。
        LambdaUpdateWrapper<ReservationOrder> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(ReservationOrder::getReservationOrderId, reservationOrderId)
                .eq(ReservationOrder::getReservationStatus, ordering)
                .set(ReservationOrder::getReservationStatus, failed)
                .set(ReservationOrder::getStatusMsg, statusMsg)
                .set(ReservationOrder::getUpdateTime, DateUtils.getNowDate())
                .set(ReservationOrder::getUpdateBy, "system");
        return update(wrapper);
    }

    @Override
    public boolean verifyReservationOrder(Long reservationOrderId, ReservationUser user){
        ReservationOrder order = getById(reservationOrderId);
        if(order == null) {
            throw new ServiceException("订单不存在");
        }

        String verifyBy = user.getName();
        if(Strings.isBlank(verifyBy)) {
            List<UserIdentityVO> userIdentityVOS = userIdentityService.selectUserIdentityByReservationUserId(
                    user.getReservationUserId(), List.of(false));
            if(!userIdentityVOS.isEmpty()) {
                UserIdentityVO identityVO = userIdentityVOS.get(0);
                order.setVerifyBy(identityVO.getName());
                order.setUpdateBy(identityVO.getName());
            }
        }else {
            order.setVerifyBy(user.getName());
            order.setUpdateBy(user.getName());
        }

        order.setReservationStatus(ReservationOrderStatus.COMPLETED.getStatus());
        order.setStatusMsg(ReservationOrderStatus.COMPLETED.getName());
        order.setVerifyTime(DateUtils.getNowDate());
        order.setUpdateTime(DateUtils.getNowDate());
        return updateById(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelReservationOrder(Long reservationOrderId) {
        ReservationOrder order = getById(reservationOrderId);
        if (order == null) {
            throw new ServiceException("订单不存在");
        }
        // 仅「待核销」可取消：已核销 / 已过期 / 已取消 / 预约中 / 预约失败都不允许，避免状态被随意回退
        if (!Objects.equals(ReservationOrderStatus.WAIT_VERIFY.getStatus(), order.getReservationStatus())) {
            ReservationOrderStatus current = Arrays.stream(ReservationOrderStatus.values())
                    .filter(s -> Objects.equals(s.getStatus(), order.getReservationStatus()))
                    .findFirst().orElse(null);
            throw new ServiceException("仅待核销订单可取消，当前状态："
                    + (current == null ? "未知" : current.getName()));
        }
        // 与小程序端 cancelReservationOrder 口径一致：只改状态（内部会写 cancel_time / update_by），
        // 不回补时段库存，取消释放的名额不参与当天重新放号。
        return updateReservationOrderStatus(reservationOrderId, ReservationOrderStatus.CANCELED,
                ReservationOrderStatus.CANCELED.getName());
    }

    @Override
    public ReservationOrder manualGenerateOrder(ReservationOrderManualReq req) {
        Projects project = projectsService.getById(req.getProjectId());
        if (project == null || !ProjectStatus.NORMAL.getCode().equals(project.getStatus())) {
            throw new ServiceException("预约项目不存在或已停用");
        }
        List<FollowerReq> compUsers = req.getCompUsers();
        Integer travelerCount = project.getTravelerCount();
        if (compUsers != null && travelerCount != null && compUsers.size() > travelerCount) {
            throw new ServiceException("随行人数不能超过" + travelerCount + "人");
        }

        // 后台补录不绑定会员：写死哨兵 ID 会让所有手动订单在预约频次校验里被算成同一个人
        req.setReservationUserId(null);
        req.setGuestsNum(compUsers == null ? 1 : compUsers.size() + 1);
        // 直接待核销：小程序端的「预约中」(4) 依赖 MQ 消费者流转，后台接口不发 MQ 会永远卡在 4
        req.setReservationStatus(ReservationOrderStatus.WAIT_VERIFY.getStatus());

        IdType idType = this.verifyManualGenerateOrderReq(req);
        if(idType.equals(IdType.ID_CARD)) {
            aliIdCheckUtil.checkUserIdentify(req.getName(), req.getIdNum());
        }
        // 与小程序端一致：证件类型统一以数字编码入库（1~5，见 IdType）
        req.setIdType(idType.getType());

        ReservationOrderReq orderReq = new ReservationOrderReq();
        BeanUtils.copyProperties(req, orderReq);
        orderReq.setStatusMsg("后台手动添加");
        return this.doSaveReservationOrder(orderReq, OrderSource.MANUAL);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateUnVerifyOrderToExpire() {
        // 截断到分钟：Quartz 常在整点后几秒触发（如 11:00:03），不截断会让「11:00 结束的那一段」
        // 晚几秒才被判过期；截断后 11:00 触发即视为 11:00 整，判定与业务直觉一致
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        List<Projects> projects = projectsService.list();
        int total = 0;

        for (Projects project : projects) {
            int intervalSecond = resolveIntervalSecond(project);
            // 时段结束 = 时段起点 + 时长，故「结束 <= now」等价于「起点 <= now - 时长」：
            // 例 11:00 触发、时长 30 分钟 → cutoff = 10:30 → 10:30 及更早的时段全部过期，
            // 11:00 这一段的结束时间是 11:30，仍保留为待核销
            LocalDateTime cutoff = now.minusSeconds(intervalSecond);
            int rows = baseMapper.batchUpdateUnVerifyOrderToExpire(project.getProjectId(), cutoff);
            total += rows;
            // 每个项目一条日志，便于对账「哪个项目、按什么时长、切到哪一刻、过期多少单」
            log.info("expire unverified orders, projectId:{}, intervalSecond:{}, cutoff:{}, expired:{}",
                    project.getProjectId(), intervalSecond, cutoff, rows);
        }

        // 兜底：项目已被软删/查不到时拿不到时段时长，退回旧口径「跨天即过期」，
        // 避免这些订单永久停在待核销（今天 00:00 之后的仍交给主路径判定）
        LocalDateTime dayStart = now.toLocalDate().atStartOfDay();
        int orphan = baseMapper.batchUpdateUnVerifyOrderToExpireOrphan(dayStart);
        total += orphan;

        log.info("batchUpdateUnVerifyOrderToExpire done, now:{}, projects:{}, orphanExpired:{}, totalExpired:{}",
                now, projects.size(), orphan, total);
    }

    /**
     * 时段时长（秒）：取项目配置的 reservation_interval_second；
     * 未配置/配错时按 30 分钟兜底（与放号时段生成口径一致，见 ReservationUtil#extractReservationTimes）。
     */
    private int resolveIntervalSecond(Projects project) {
        Integer interval = project.getReservationIntervalSecond();
        if (interval == null || interval <= 0) {
            log.warn("project reservationIntervalSecond invalid, fallback to {}s, projectId:{}, value:{}",
                    RESERVATION_DEFAULT_INTERVAL_SECOND, project.getProjectId(), interval);
            return RESERVATION_DEFAULT_INTERVAL_SECOND;
        }
        return interval;
    }

    public String generateReservationVerifyCode(String reservationNum) {
        String key = String.format(RESERVATION_ORDER_VERIFY_CODE, reservationNum);
        String verifyCode = UUID.randomUUID().toString();
        // TTL 与回给前端的时长取自同一处解析结果，倒计时才能与 Redis 严格对齐
        redisService.setCacheObject(key, verifyCode, resolveVerifyCodeEffectiveDuration(), TimeUnit.MINUTES);
        return verifyCode;
    }

    @Override
    public OrderVerifyCodeResp refreshReservationVerifyCode(String reservationNum) {
        ReservationOrder order = selectReservationOrderByNum(reservationNum);
        if (order == null) {
            throw new ServiceException("未找到该预约单");
        }
        // 小程序预约订单与后台手动添加订单统一处理：都换发一次性码并带上本次有效期。
        // 手动订单的核销端不校验 Redis 码（见 MinaAppService#verifyReservationOrder），
        // 因此这里写缓存只影响后台展示与倒计时，不改变核销行为。
        Long duration = resolveVerifyCodeEffectiveDuration();
        return OrderVerifyCodeResp.builder()
                .verifyCode(generateReservationVerifyCode(reservationNum))
                .verifyCodeEffectiveDuration(duration)
                .build();
    }

    /** 核销码有效时长（分钟）：未配置 / 配错时兜底 1 分钟，避免写 Redis 时 TTL 为 null */
    private long resolveVerifyCodeEffectiveDuration() {
        Long duration = spasConfig.getVerifyCodeEffectiveDuration();
        return (duration == null || duration <= 0) ? 1L : duration;
    }
}
