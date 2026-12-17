package com.amy.sunpalaceartspace.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.amy.common.core.exception.ServiceException;
import com.amy.common.core.utils.DateUtils;
import com.amy.common.redis.service.RedisService;
import com.amy.sunpalaceartspace.config.SpasConfig;
import com.amy.sunpalaceartspace.domain.criteria.ReservationOrderStockScope;
import com.amy.sunpalaceartspace.domain.dto.AliIdCheckDto;
import com.amy.sunpalaceartspace.domain.entity.*;
import com.amy.sunpalaceartspace.domain.req.UserIdentityReq;
import com.amy.sunpalaceartspace.domain.resp.OrderVerifyCodeResp;
import com.amy.sunpalaceartspace.domain.resp.mina.*;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderVO;
import com.amy.sunpalaceartspace.domain.vo.UserIdentityVO;
import com.amy.sunpalaceartspace.enums.*;
import com.amy.sunpalaceartspace.mapper.MinaNoticeMapper;
import com.amy.sunpalaceartspace.utils.AliIdCheckUtil;
import com.amy.sunpalaceartspace.utils.IdVerifyUtil;
import com.amy.sunpalaceartspace.utils.PhoneVerifyUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static com.amy.sunpalaceartspace.constant.SpasConstant.CASH_WX_API_TOKEN_OPEN_ID;
import static com.amy.sunpalaceartspace.constant.SpasConstant.RESERVATION_ORDER_VERIFY_CODE;

/**
 * @ClassName MinaAppService
 * @Description TODO
 * @Author fantasyfan
 * @Date 2026-09-19 12:00
 */
@Slf4j
@AllArgsConstructor
@Service
public class MinaAppService {
    private final IProjectsService projectsService;
    private final IReservationOrderService reservationOrderService;
    private final IReservationUserService reservationUserService;
    private final RedisService redisService;
    private final MinaAppLoginService minaAppLoginService;
    private final IUserIdentityService userIdentityService;
    private final AliIdCheckUtil aliIdCheckUtil;
    private final IReservationStockService reservationStockService;
    private final MinaNoticeMapper minaNoticeMapper;
    private final SpasConfig spasConfig;

    public IPage<MinaHomePageProjectResp> extractHomePageProjectInfo(Page<Projects> page) {
        Projects criteria = new Projects();
        criteria.setStatus(ProjectStatus.NORMAL.getCode());
        IPage<Projects> projectsIPage = projectsService.selectProjectsList(page, criteria);

        Date todayStart = DateUtils.toDate(LocalDate.now());
        String todayKey = LocalDate.now().toString();
        IPage<MinaHomePageProjectResp> pageResp = new Page<>();
        List<MinaHomePageProjectResp> list = projectsIPage.getRecords()
                .stream()
                .filter(project -> Objects.equals(project.getStatus(), ProjectStatus.NORMAL.getCode()))
                .map(project -> {
                    List<ReservationStock> stocks = reservationStockService.selectStockByIdAndTimeGe(project.getProjectId(), todayStart);

                    // 12:00 前当天照旧参与展示——即使 11:30 起当天时段已全部置为不可预约，
                    // 也要留着当天，否则「当天没了、第二天新号还没放」会让卡片既无日期也无余号可展示。
                    LocalTime now = LocalTime.now();
                    boolean todayHidden = isPastTodayHideTime(now);
                    List<ReservationStock> visibleStocks = stocks.stream()
                            .filter(stock -> !isHiddenTodaySlot(stock.getReservationTime(), todayHidden, todayKey))
                            .toList();
                    TreeMap<String, List<ReservationStock>> stocksGroupByDate = this.groupStocksByDate(visibleStocks);

                    // 余号/总量只统计「正常可预约(1)」的行：已过可预约时间(0)/手动关闭(2) 的时段不可约
                    List<ReservationStock> bookableStocks = visibleStocks.stream()
                            .filter(stock -> ReservationStockStatus.AVAILABLE.getCode().equals(stock.getStatus()))
                            .toList();

                    Integer totalReservationCount = bookableStocks.stream()
                            .mapToInt(stock -> nvl(stock.getReleaseCount()))
                            .sum();
                    Integer reservationCount = bookableStocks.stream()
                            .mapToInt(stock -> nvl(stock.getReservedCount()))
                            .sum();
                    Integer remainingReservationCount = bookableStocks.stream()
                            .mapToInt(stock -> nvl(stock.getReleaseCount()) - nvl(stock.getReservedCount()))
                            .sum();
                    String reservationStartDate = null;
                    String reservationEndDate = null;
                    String reservationStartTime = null;
                    String reservationEndTime = null;

                    if(!stocksGroupByDate.isEmpty()) {
                        Map.Entry<String, List<ReservationStock>> firstStockEntry = stocksGroupByDate.firstEntry();
                        reservationStartDate = stocksGroupByDate.firstKey();
                        reservationEndDate = stocksGroupByDate.lastKey();
                        reservationStartTime = DateUtils.parseDateToStr(DateUtils.HH_MM_SS, firstStockEntry.getValue().getFirst().getReservationTime());
                        reservationEndTime = DateUtils.parseDateToStr(DateUtils.HH_MM_SS, firstStockEntry.getValue().getLast().getReservationTime());
                    }

                    // 展示的还是今天、但已过当天预约截止时间（cut_off_time，本库 11:30）：
                    // 此时余号是 0 并不代表「号被约完了」，而是当天时段已全部不可预约。
                    // 报 FILLED(3) 会让小程序写「已约满」，与事实不符，改报 CLOSED(4)。
                    // 12:00 之后 visibleStocks 里已经是明天的行，visibleDayIsToday=false，不受影响。
                    boolean visibleDayIsToday = !stocksGroupByDate.isEmpty()
                            && todayKey.equals(stocksGroupByDate.firstKey());
                    boolean todayCutOffPassed = visibleDayIsToday && isPastCutOff(now, project.getCutOffTime(), project.getProjectId());
                    Integer reservationStatus;
                    if (visibleStocks.isEmpty()) {
                        // 12:00 之后当天已下线、而第二天的库存行还没被放号任务创建：
                        // 一个号都还没放，不能报「已约满」，报「尚未放号」。
                        reservationStatus = ReservationStatusEnum.NOT_OPEN.getValue();
                    } else if (todayCutOffPassed) {
                        reservationStatus = ReservationStatusEnum.CLOSED.getValue();
                    } else {
                        reservationStatus = calculateReservationStatus(totalReservationCount, reservationCount);
                    }

                    MinaHomePageProjectResp resp = MinaHomePageProjectResp.builder()
                            .projectId(project.getProjectId())
                            .projectName(project.getProjectName())
                            .coverArtUrl(project.getCoverArtUrl())
                            .reservationCount(project.getReservationCount())
                            .reservationStartDate(reservationStartDate)
                            .reservationEndDate(reservationEndDate)
                            .reservationStartTime(reservationStartTime)
                            .reservationEndTime(reservationEndTime)
                            .totalReservationCount(totalReservationCount)
                            .remainingReservationCount(remainingReservationCount)
                            .reservationStatus(reservationStatus)
                            .cutOffTime(project.getCutOffTime())
                            .reservationStaySecond(project.getReservationStaySecond())
                            .build();

                    BeanUtils.copyProperties(project, resp);
                    return resp;
        }).toList();
        BeanUtils.copyProperties(projectsIPage, pageResp);
        pageResp.setRecords(list);

        return pageResp;
    }

    /**
     * 由「总量 + 已占用」推导拥挤度：充足(1) / 紧张(2) / 已满(3)
     *
     * @param total 总量（<b>传「已放号」而非「总名额」</b>，才与 {@link #toTimeDetail} 的余量口径一致）
     * @param used  已占用量
     */
    private Integer calculateReservationStatus(Integer total, Integer used) {
        int t = nvl(total);
        int u = nvl(used);
        if (t <= 0 || u >= t) {
            return ReservationStatusEnum.FILLED.getValue();
        }
        int percent = u * 100 / t;
        return percent > 80 ? ReservationStatusEnum.TIGHT.getValue() : ReservationStatusEnum.AMPLE.getValue();
    }

    /** null 安全取值 */
    private static int nvl(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 小程序预订页：项目预约须知 + 各日期各时段的号源明细。
     *
     * <p><b>数据源是库存表 {@code biz_spas_reservation_stock}。</b>
     *
     * <p>统计范围：该项目 <b>今天及以后</b> 的全部库存行。{@code reservation_time}
     * {@code DATETIME}（形如 {@code 2026-09-28 09:30:00}），按「>= 今天 00:00:00」范围查询。</p>
     *
     * @param projectId 项目ID
     */
    public MinaProjectReservationInfoResp extractProjectReservationInfo(Long projectId) {
        Projects project = projectsService.getBaseMapper().selectById(projectId);
        if (project == null) {
            throw new ServiceException("项目不存在或已下架");
        }

        MinaProjectReservationInfoResp resp = MinaProjectReservationInfoResp.builder()
                .reservationNotes(project.getReservationNotes())
                .reservationDetails(new LinkedList<>())
                .reservationCount(project.getReservationCount())
                .build();

        Date todayStart = DateUtils.toDate(LocalDate.now());
        List<ReservationStock> stocks = reservationStockService.selectStockByIdAndTimeGe(projectId, todayStart);
        if (stocks.isEmpty()) {
            log.info("项目当天及以后暂无库存记录: projectId:{} today:{}", projectId, todayStart);
            return resp;
        }
        // 按日期分组（TreeMap 保证日期升序）；日期 key 直接从 DATETIME 字段格式化得到 yyyy-MM-dd
        Map<String, List<ReservationStock>> stocksByDate = groupStocksByDate(stocks);

        // 过了中午 12:00（第二天放号时刻）：当天号源不再对外展示，整组不返回。
        // 12:00 前照旧返回当天（即使 11:30 起已全部置为不可预约）——那半小时里第二天的新号还没放出来，
        // 提前藏掉当天会让页面「当天没了、明天还没号」，出现空窗。
        LocalTime now = LocalTime.now();
        boolean todayHidden = isPastTodayHideTime(now);
        String todayKey = LocalDate.now().toString();

        stocksByDate.forEach((datePrefix, dayStocks) -> {
            if (todayHidden && todayKey.equals(datePrefix)) {
                log.info("skip today's reservation info after 12:00, projectId:{}, date:{}, now:{}",
                        projectId, datePrefix, now);
                return;
            }
            // 同一天内按时段升序
            dayStocks.sort(Comparator.comparing(ReservationStock::getReservationTime));
            MinaProjectReservationInfoResp.ReservationDetails reservationDetails =
                    MinaProjectReservationInfoResp.ReservationDetails
                            .builder()
                            .reservationDate(datePrefix)
                            .reservationTimeDetails(new LinkedList<>())
                            .build();
            dayStocks.forEach(stock ->
                    reservationDetails.getReservationTimeDetails().add(toTimeDetail(stock)));
            resp.getReservationDetails().add(reservationDetails);
        });
        return resp;
    }

    /**
     * 当天预约信息的下线时刻：中午 12:00（第二天名额的放号时刻）。
     *
     * <p><b>刻意不用项目的 cut_off_time（本库 11:30）</b>：11:30 只是当天「停止放号/停止下单」的时刻，
     * 第二天的新号要到 12:00 才放出。若 11:30 就把当天从接口里去掉，11:30–12:00 这半小时
     * 会出现「当天没了、明天还没放号」的空窗，小程序上什么都选不到。
     * 因此统一按 12:00 下线：12:00 前照旧返回当天（哪怕时段已全部不可预约），12:00 起不再返回。</p>
     */
    private static final LocalTime TODAY_HIDE_TIME = LocalTime.NOON;

    /** 是否已过「当天预约信息下线时刻」（12:00，含正点） */
    private static boolean isPastTodayHideTime(LocalTime now) {
        return !now.isBefore(TODAY_HIDE_TIME);
    }

    /**
     * 是否已过项目「当天预约截止时间」（cut_off_time，形如 "11:30:00"，含正点）。
     * 未配置或格式非法时按 12:00 兜底并 warn —— 与当天信息下线时刻保持一致。
     */
    private boolean isPastCutOff(LocalTime now, String cutOffTime, Long projectId) {
        if (cutOffTime == null || cutOffTime.isBlank()) {
            return !now.isBefore(TODAY_HIDE_TIME);
        }
        try {
            return !now.isBefore(LocalTime.parse(cutOffTime));
        } catch (DateTimeParseException e) {
            log.warn("invalid cut_off_time on homepage, fallback to noon: projectId:{}, cutOffTime:{}",
                    projectId, cutOffTime);
            return !now.isBefore(TODAY_HIDE_TIME);
        }
    }

    /**
     * 该库存行是否属于「今天且今天已下线」。
     * 12:00 起当天所有时段都不再对外展示（整组剔除，不逐段判断 status）。
     */
    private static boolean isHiddenTodaySlot(Date reservationTime, boolean todayHidden, String todayKey) {
        return todayHidden && reservationTime != null
                && todayKey.equals(DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD, reservationTime));
    }

    private TreeMap<String, List<ReservationStock>> groupStocksByDate(List<ReservationStock> stocks) {        TreeMap<String, List<ReservationStock>> stocksByDate = new TreeMap<>();
        for (ReservationStock stock : stocks) {
            Date reservationTime = stock.getReservationTime();
            if (reservationTime == null) {
                log.warn("库存记录 reservation_time 为空，已跳过: stockId:{}", stock.getReservationStockId());
                continue;
            }
            String dateKey = DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD, reservationTime);
            stocksByDate.computeIfAbsent(dateKey, key -> new LinkedList<>()).add(stock);
        }
        return stocksByDate;
    }

    /**
     * 库存行 → 小程序时段明细
     *
     * <p><b>余量口径 = 已放号 - 已预约</b>，与 Redis 库存缓存（{@code reserve.lua} 实际扣减的那个值）
     * 保持一致。不用「总名额 - 已预约」：分批放号期间尚未放出的名额会被算进余量，
     * 页面显示有余号、提交却被判「名额已满」。</p>
     *
     * <p><b>非「正常可预约」的库存行同样返回</b>（这是本次改造的核心收益之一）：
     * 已过可预约时间(0)、手动设置不可预约(2) 都置为 {@link ReservationStatusEnum#CLOSED}、余量 0，
     * 由前端置灰展示。</p>
     */
    private MinaProjectReservationInfoResp.ReservationTimeDetails toTimeDetail(ReservationStock stock) {
        Date reservationTime = stock.getReservationTime();
        String slotLabel = DateUtils.parseDateToStr(DateUtils.HH_MM_SS, reservationTime);

        // status 为 null 或非「正常可预约」，一律按不可预约处理：宁可置灰，也不能把约不了的时段放给用户点
        if (!ReservationStockStatus.AVAILABLE.getCode().equals(stock.getStatus())) {
            return MinaProjectReservationInfoResp.ReservationTimeDetails
                    .builder()
                    .reservationTime(slotLabel)
                    .remainingReservationCount(0)
                    .reservationStatus(ReservationStatusEnum.CLOSED.getValue())
                    .build();
        }

        int released = nvl(stock.getReleaseCount());
        int reserved = nvl(stock.getReservedCount());
        // 分母取「已放号」：只衡量已放出来的这批被占了多少，与 remainder 口径一致
        return MinaProjectReservationInfoResp.ReservationTimeDetails
                .builder()
                .reservationTime(slotLabel)
                .remainingReservationCount(Math.max(0, released - reserved))
                .reservationStatus(calculateReservationStatus(released, reserved))
                .build();
    }

    public MinaReservationUserInfoResp extractReservationUserInfo(String token) {
        Object openId = redisService.getCacheObject(String.format(CASH_WX_API_TOKEN_OPEN_ID, token));
        ReservationUser userInfo = reservationUserService.selectUserInfoByOpenId((String) openId);

        MinaReservationUserInfoResp build = MinaReservationUserInfoResp.builder()
                .reservationUserId(userInfo.getReservationUserId())
                .type(userInfo.getType())
                .nickname(userInfo.getNickname())
                .phone(userInfo.getPhone())
                .idNum(userInfo.getIdNum())
                .name(userInfo.getName())
                .idType(userInfo.getType())
                .avatarImgUrl(userInfo.getAvatarImgUrl())
                .isVerified(userInfo.getIsVerified())
                .build();
        return build;
    }

    public ReservationOrderVO extractReservationOrderInfo(String orderNum) {
        ReservationOrderVO vo = reservationOrderService.selectReservationOrderVoByNum(orderNum);
        if (vo == null) {
            throw new ServiceException("未找到该预约单");
        }
        // 如果订单已经核销，不再返回核销码
        if(!Objects.equals(ReservationOrderStatus.WAIT_VERIFY.getStatus(), vo.getReservationStatus())) {
            return vo;
        }

        String key = String.format(RESERVATION_ORDER_VERIFY_CODE, orderNum);
        Object verifyCode = redisService.getCacheObject(key);
        if(null == verifyCode) {
            verifyCode = UUID.randomUUID().toString();
            redisService.setCacheObject(key, verifyCode, spasConfig.getVerifyCodeEffectiveDuration(), TimeUnit.MINUTES);
        }
        vo.setVerifyCode(verifyCode.toString());
        vo.setVerifyCodeEffectiveDuration(spasConfig.getVerifyCodeEffectiveDuration());

        return vo;
    }

    /**
     * 小程序「预约详情」重新获取核销码。
     *
     * <p>详情接口 extractReservationOrderInfo 只会复用 Redis 中未过期的旧码，
     * 不能用来做倒计时刷新；这里强制换发一枚新码并重置 TTL，返回给前端按
     * verifyCodeEffectiveDuration 倒计时，归零时再次调用本方法。</p>
     *
     * <p>与后台取码接口的区别：本接口带 @MinaApiAuth，会按 spasToken 查出会员并
     * 校验「订单属于本人 + 当前待核销」，避免任意登录用户刷新他人订单的核销码。</p>
     */
    public MinaVerifyCodeResp refreshReservationOrderVerifyCode(String token, String orderNum) {
        ReservationUser user = minaAppLoginService.getUserByToken(token);
        ReservationOrder order = reservationOrderService.selectReservationOrderByNum(orderNum);
        if (order == null) {
            throw new ServiceException("未找到该预约单");
        }
        if (!Objects.equals(user.getReservationUserId(), order.getReservationUserId())) {
            throw new ServiceException("非本人订单");
        }
        if (!Objects.equals(ReservationOrderStatus.WAIT_VERIFY.getStatus(), order.getReservationStatus())) {
            throw new ServiceException("该订单当前不是待核销状态");
        }
        // 复用后台刷新方法：强制换发新码并覆盖 Redis，码与本次 TTL 一并返回
        OrderVerifyCodeResp issued = reservationOrderService.refreshReservationVerifyCode(orderNum);
        return MinaVerifyCodeResp.builder()
                .verifyCode(issued.getVerifyCode())
                .verifyCodeEffectiveDuration(issued.getVerifyCodeEffectiveDuration())
                .build();
    }

    @Transactional
    public boolean verifyReservationOrder(String orderNum, String verifyCode, ReservationUser user) {
        ReservationOrder reservationOrder = reservationOrderService.selectReservationOrderByNum(orderNum);
        Integer orderSource = reservationOrder.getOrderSource();
        // 小程序订单的核销码有效期验证
        if(OrderSource.MINA == OrderSource.fromCode(orderSource)) {
            Object verifyCodeCash = redisService.getCacheObject(String.format(RESERVATION_ORDER_VERIFY_CODE, orderNum));
            if(null == verifyCodeCash || !verifyCodeCash.toString().equals(verifyCode)) {
                throw new ServiceException("核销码已过期");
            }
        }
        Date reservationTime = reservationOrder.getReservationTime();
        Date reservationDate = DateUtils.toDate(reservationTime.toInstant().atZone(ZoneId.systemDefault()).toLocalDate());
        Date nowDate = DateUtils.parseDate(DateUtils.getDate());
        if(nowDate.before(reservationDate)) {
            throw new ServiceException("预约时间未到，无法核销");
        }else if(nowDate.after(reservationDate)) {
            throw new ServiceException("预约时间已过，无法核销");
        }

        //校验订单是否待核销状态
        Integer reservationStatus = reservationOrder.getReservationStatus();
        if(!Objects.equals(ReservationOrderStatus.WAIT_VERIFY.getStatus(), reservationStatus)) {
            ReservationOrderStatus statusEnum = ReservationOrderStatus.fromCode(reservationStatus);
            throw new ServiceException("该订单当前不是待核销状态: " + statusEnum.getName());
        }

        boolean verifyFlag = reservationOrderService.verifyReservationOrder(reservationOrder.getReservationOrderId(), user);;
        log.info("verifyReservationOrder: {} result: {}", orderNum, verifyFlag);
        return verifyFlag;
    }

    /**
     * 小程序端取消预约订单（仅订单本人、仅「待核销」状态可取消）
     *
     * <p>与「已过期」的处理口径保持一致：只变更订单状态，不回补时段库存
     * （取消释放的名额不参与当天重新放号）。</p>
     *
     * @param token    小程序鉴权 token
     * @param orderNum 预约单号
     * @return 是否取消成功
     */
    @Transactional
    public boolean cancelReservationOrder(String token, String orderNum) {
        ReservationUser user = minaAppLoginService.getUserByToken(token);
        ReservationOrder reservationOrder = reservationOrderService.selectReservationOrderByNum(orderNum);
        if (reservationOrder == null) {
            throw new ServiceException("未找到该预约单");
        }

        //仅允许订单本人取消
        if (!Objects.equals(user.getReservationUserId(), reservationOrder.getReservationUserId())) {
            throw new ServiceException("无权取消该预约单");
        }

        //校验订单是否待核销状态
        Integer reservationStatus = reservationOrder.getReservationStatus();
        if (!Objects.equals(ReservationOrderStatus.WAIT_VERIFY.getStatus(), reservationStatus)) {
            ReservationOrderStatus statusEnum = ReservationOrderStatus.fromCode(reservationStatus);
            throw new ServiceException("该订单当前不是待核销状态: " + statusEnum.getName());
        }

        boolean cancelFlag = reservationOrderService.updateReservationOrderStatus(
                reservationOrder.getReservationOrderId(),
                ReservationOrderStatus.CANCELED,
                ReservationOrderStatus.CANCELED.getName());
        log.info("cancelReservationOrder: {} user: {} result: {}", orderNum, user.getReservationUserId(), cancelFlag);
        return cancelFlag;
    }

    @Transactional
    public boolean realNameVerifyUser(ReservationUser user, UserIdentityReq req) {
        boolean verify = IdVerifyUtil.verify(req.getIdType(), req.getIdNum());
        if(!verify) {
            throw new ServiceException("证件号码格式不正确，请检查后重新输入");
        }
        if(user.getIsVerified()) {
            throw new ServiceException("用户已实名验证，无需重复验证");
        }
        boolean b = userIdentityService.checkExistReservationUser(user.getReservationUserId(), req.getIdNum(), false);
        if(b) {
            throw new ServiceException("已存在相同身份号的记录，请勿重复添加");
        }
        // 如果是身份证，实名认证
        if(req.getIdType().equals(IdType.ID_CARD)){
            AliIdCheckDto.ResultDTO data = verifyRealNameInfo(req);
            AliIdCheckDto.ResultDTO.IdCardInforDTO idCardInfor = data.getIdCardInfor();
            if (idCardInfor == null) {
                throw new ServiceException("身份核验结果缺少证件信息，请稍后重试");
            }
            int gender = GenderEnum.getCodeFromDesc(idCardInfor.getSex());
            req.setGender(gender);
        }

        log.info("start to save/update user identity info, user:{}", req);
        userIdentityService.updateOrSaveUserIdentityAfterRealVerify(req);
        log.info("save/update user identify completed");

        log.info("update reservation user verify status, userId:{}", req.getUserIdentityId());
        user.setName(req.getName());
        user.setPhone(req.getPhone());
        user.setIsVerified(true);
        user.setIdNum(req.getIdNum());
        user.setType(IdType.ID_CARD.getType());
        user.setUpdateTime(new Date());
        reservationUserService.saveOrUpdate(user);
        log.info("update reservation user verify status completed");

        return true;
    }

    public List<UserIdentityVO> addFollower(ReservationUser user, UserIdentityReq req) {
        boolean verify = IdVerifyUtil.verify(req.getIdType(), req.getIdNum());
        if(!verify) {
            throw new ServiceException("证件号码格式不正确，请检查后重新输入");
        }
        boolean conflictWithReservationUserIdentity = userIdentityService.checkExistReservationUser(user.getReservationUserId(), req.getIdNum(), false);
        if(conflictWithReservationUserIdentity) {
            throw new ServiceException("与预约人信息相同，请勿重复添加");
        }

        boolean b = userIdentityService.checkExistReservationUser(user.getReservationUserId(), req.getIdNum(), true);
        if(b) {
            throw new ServiceException("已存在相同身份号的记录，请勿重复添加");
        }

        // 如果是身份证，实名认证
        if(req.getIdType().equals(IdType.ID_CARD)){
            AliIdCheckDto.ResultDTO data = verifyRealNameInfo(req);
            AliIdCheckDto.ResultDTO.IdCardInforDTO idCardInfor = data.getIdCardInfor();
            if (idCardInfor == null) {
                throw new ServiceException("身份核验结果缺少证件信息，请稍后重试");
            }
            int gender = GenderEnum.getCodeFromDesc(idCardInfor.getSex());
            req.setGender(gender);
        }

        // 更新或添加随行人
        log.info("start to save/update follower info, user:{}", req);
        userIdentityService.updateOrSaveUserIdentityAfterRealVerify(req);
        log.info("save/update follower completed");

        // 查询预约用户的所有随行人并返回
        return getUserAndFollowerIdentity(user.getReservationUserId());
    }

    public List<UserIdentityVO> getUserAndFollowerIdentity(Long reservationUserId) {
        UserIdentity userIdentity = new UserIdentity();
        userIdentity.setReservationUserId(reservationUserId);
        IPage<UserIdentityVO> userIdentityVOIPage = userIdentityService.selectUserIdentityList(new Page<>(1,100), userIdentity);
        if(null == userIdentityVOIPage) {
            return Collections.emptyList();
        }
        return userIdentityVOIPage.getRecords();
    }

    /**
     * 小程序端修改随行人信息
     *
     * <p>仅允许修改本人名下、且 {@code is_follower=true} 的记录；修改证件号时做格式校验
     * 与全局查重（排除本记录），身份证走阿里实名核验并回填性别。</p>
     *
     * @param user 当前登录会员
     * @param req  随行人信息（userIdentityId 必填）
     * @return 修改后该会员的所有随行人列表
     */
    @Transactional
    public List<UserIdentityVO> updateFollower(ReservationUser user, UserIdentityReq req) {
        if (req.getUserIdentityId() == null) {
            throw new ServiceException("缺少随行人记录ID");
        }
        UserIdentity identity = userIdentityService.getById(req.getUserIdentityId());
        if (identity == null) {
            throw new ServiceException("随行人信息不存在或已删除");
        }
        // 仅允许维护本人名下的随行人记录
        if (!Objects.equals(identity.getReservationUserId(), user.getReservationUserId())) {
            throw new ServiceException("无权修改该随行人信息");
        }
        if (!Boolean.TRUE.equals(identity.getIsFollower())) {
            throw new ServiceException("该记录不是随行人，无法通过此接口修改");
        }

        boolean verify = IdVerifyUtil.verify(req.getIdType(), req.getIdNum());
        if (!verify) {
            throw new ServiceException("证件号码格式不正确，请检查后重新输入");
        }
        // 证件号查重：排除本记录自身
        boolean duplicated = userIdentityService.count(
                new LambdaQueryWrapper<UserIdentity>()
                        .eq(UserIdentity::getReservationUserId, user.getReservationUserId())
                        .eq(UserIdentity::getIdNum, req.getIdNum())
                        .eq(UserIdentity::getIsFollower, true)
                        .ne(UserIdentity::getUserIdentityId, req.getUserIdentityId())) > 0;
        if (duplicated) {
            throw new ServiceException("已存在相同身份号的记录，请勿重复添加");
        }

        // 如果是身份证，实名认证
        String nameOld = identity.getName();
        String idNumOld = identity.getIdNum();
        if (req.getIdType().equals(IdType.ID_CARD) && (!req.getName().equals(nameOld) || !req.getIdNum().equals(idNumOld))) {
            AliIdCheckDto.ResultDTO data = verifyRealNameInfo(req);
            AliIdCheckDto.ResultDTO.IdCardInforDTO idCardInfor = data.getIdCardInfor();
            if (idCardInfor == null) {
                throw new ServiceException("身份核验结果缺少证件信息，请稍后重试");
            }
            int gender = GenderEnum.getCodeFromDesc(idCardInfor.getSex());
            req.setGender(gender);
        }

        // 维持原归属与随行人标记，避免调用方篡改归属关系
        req.setReservationUserId(identity.getReservationUserId());
        req.setIsFollower(true);
        log.info("start to update follower info, user:{}, identityId:{}", user.getReservationUserId(), req.getUserIdentityId());
        userIdentityService.updateUserIdentity(req);
        log.info("update follower completed");

        return getUserAndFollowerIdentity(user.getReservationUserId());
    }

    /**
     * 小程序端删除随行人（软删除，{@link com.amy.common.core.web.domain.BaseEntity} del_flag 置 1）
     *
     * @param user           当前登录会员
     * @param userIdentityId 随行人记录ID
     * @return 删除后该会员的所有随行人列表
     */
    @Transactional
    public List<UserIdentityVO> deleteFollower(ReservationUser user, Long userIdentityId) {
        UserIdentity identity = userIdentityService.getById(userIdentityId);
        if (identity == null) {
            throw new ServiceException("随行人信息不存在或已删除");
        }
        // 仅允许删除本人名下的随行人记录
        if (!Objects.equals(identity.getReservationUserId(), user.getReservationUserId())) {
            throw new ServiceException("无权删除该随行人信息");
        }
        if (!Boolean.TRUE.equals(identity.getIsFollower())) {
            throw new ServiceException("该记录不是随行人，无法通过此接口删除");
        }

        log.info("start to delete follower, user:{}, identityId:{}", user.getReservationUserId(), userIdentityId);
        userIdentityService.removeUserIdentityByIds(new Long[]{userIdentityId});
        log.info("delete follower completed");

        return getUserAndFollowerIdentity(user.getReservationUserId());
    }

    private AliIdCheckDto.ResultDTO verifyRealNameInfo(UserIdentityReq req) {
        // 调阿里接口验证身份信息
        AliIdCheckDto aliIdCheckDto = aliIdCheckUtil.checkUserIdentify(req.getName(), req.getIdNum());
        if (aliIdCheckDto == null) {
            throw new ServiceException("身份核验服务异常，请稍后重试");
        }
        AliIdCheckDto.ResultDTO data = aliIdCheckDto.getResult();
        if (data == null || !Boolean.TRUE.equals(data.getIsok())) {
            throw new ServiceException("身份信息验证失败，请检查姓名和证件号码是否正确");
        }
        return data;
    }

    /**
     * 小程序端「预约动态」：展示<b>最近放号那天</b>的预约订单。
     * <ol>
     *   <li>一条 SQL 取 {@code biz_spas_reservation_stock} 中 {@code reservation_time >= 今天 00:00}
     *       且<b>最晚</b>的那一条库存行（{@code order by reservation_time desc limit 1}，不筛 status）。
     *       库存行是按批次逐日放号的，所以这一行就代表「最近一次放号的那一天」：
     *       12:00 之前是今天最后一段，12:00 释放明天名额后是明天最后一段；</li>
     *   <li>库存行是「时段」粒度，而订单要按整天展示，所以取该行所在自然日的
     *       {@code [当天 00:00, 次日 00:00)} 作为订单查询区间；</li>
     *   <li>用「项目 + 该日期」去 {@code biz_spas_reservation_order} 匹配订单——只有这一天，
     *       不会把前一天（今天）的订单一起带出来；该天还没人约就返回空列表，属正常。</li>
     * </ol>
     *
     * <p>随行人也作为一条独立记录返回（与预约人同一预约时间），手机号同样脱敏；
     * 顺序为「预约人 → 该订单随行人」，再进入下一笔订单。</p>
     *
     * @param projectId 预留的项目过滤条件，前端当前不传；null 表示不限项目（此时以最新一条库存行所属项目为准）
     * @return 预约记录列表（姓名、脱敏手机号、预约时间），按预约时间、项目ID升序
     */
    public List<NextDayReservationOrderResp> getNextDayReservationOrder(Long projectId) {
        ZoneId zone = ZoneId.systemDefault();
        Date todayStart = Date.from(LocalDate.now(zone).atStartOfDay(zone).toInstant());

        // 一条 SQL 取「最近放号的那一天」的最后一条库存行（不筛 status、不捞全量回内存比较）：
        //   12:00 之前 = 今天最后一段；12:00 释放明天名额后 = 明天最后一段；
        //   11:30~12:00 今天已关、明天还没放的窗口里，最晚的仍然是今天的行，不会空窗。
        ReservationStock latestStock = reservationStockService.selectLatestStock(projectId, todayStart);
        if (latestStock == null || latestStock.getReservationTime() == null || latestStock.getProjectId() == null) {
            return List.of();
        }

        // 库存行是「时段」粒度（一天多个 30 分钟段），而订单要按整天返回，
        // 所以取最新一行所在的那一天，作为订单查询的日期区间（左闭右开）。
        LocalDate targetDay = toLocalDate(latestStock.getReservationTime(), zone);
        ReservationOrderStockScope scope = ReservationOrderStockScope.builder()
                .projectId(latestStock.getProjectId())
                .startTime(Date.from(targetDay.atStartOfDay(zone).toInstant()))
                .endTime(Date.from(targetDay.plusDays(1).atStartOfDay(zone).toInstant()))
                .build();
        log.info("getNextDayReservationOrder targetDay:{}, projectId:{}, latestStockTime:{}",
                targetDay, latestStock.getProjectId(), latestStock.getReservationTime());

        List<ReservationOrderVO> orders = reservationOrderService.selectReservationOrdersByStockScopes(List.of(scope));
        return orders.stream().flatMap(vo -> {
            NextDayReservationOrderResp main = new NextDayReservationOrderResp();
            BeanUtils.copyProperties(vo, main);
            // 手机号脱敏：这个接口面向小程序端公开展示，不应暴露完整号码
            main.setPhone(PhoneVerifyUtil.maskPhone(vo.getPhone()));

            if (vo.getCompUsers() == null || vo.getCompUsers().isEmpty()) {
                return Stream.of(main);
            }
            // 一条订单展开为多条预约记录：预约人 + 各随行人（共用预约时间）
            List<NextDayReservationOrderResp> records = new ArrayList<>(vo.getCompUsers().size() + 1);
            records.add(main);
            for (String compUserJson : vo.getCompUsers()) {
                JSONObject compUser = parseCompUser(compUserJson);
                if (compUser == null) {
                    continue;
                }
                String name = compUser.getString("name");
                // 姓名为空的历史脏数据不展示：公开动态里无人名记录没有意义
                if (name == null || name.isBlank()) {
                    continue;
                }
                records.add(NextDayReservationOrderResp.builder()
                        .name(name)
                        .phone(PhoneVerifyUtil.maskPhone(compUser.getString("phone")))
                        .reservationTime(vo.getReservationTime())
                        .build());
            }
            return records.stream();
        }).toList();
    }

    /** DATETIME 列 → 本地日期；null 安全，供「按自然日」分组/取日使用 */
    private static LocalDate toLocalDate(Date time, ZoneId zone) {
        return time == null ? null : time.toInstant().atZone(zone).toLocalDate();
    }

    /** 解析单条随行人 JSON；历史脏数据返回 null 跳过，不影响其它记录展示。日志不打印原始 JSON 避免泄露证件号 */
    private JSONObject parseCompUser(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.parseObject(json);
        } catch (Exception e) {
            log.warn("预约动态随行人数据解析失败，已跳过该条", e);
            return null;
        }
    }

    /** 公告状态（sys_notice.status）：0=正常，1=关闭 */
    private static final String NOTICE_STATUS_NORMAL = "0";
    /** 公告列表单次返回上限，防止恶意传大 limit 拖库 */
    private static final int NOTICE_MAX_LIMIT = 50;
    /** 「关于我们」公告：后台 sys_notice 的 title / type（1通知 2公告） */
    private static final String NOTICE_TITLE_ABOUT_US = "AboutUs";
    private static final String NOTICE_TYPE_ABOUT_US = "2";

    /**
     * 小程序公告列表：只取「正常」状态的公告，按发布时间倒序，不带正文
     *
     * <p>数据源为后台管理的 {@code sys_notice} 表，只读。limit 会被收敛到 1~50。</p>
     *
     * @param limit 期望条数（首页卡片传 2，公告列表页传 50）
     * @return 公告列表（标题/类型/封面图/发布时间）
     */
    public List<MinaNoticeItemResp> listMinaNotices(Integer limit) {
        int safeLimit = limit == null ? 10 : Math.min(Math.max(limit, 1), NOTICE_MAX_LIMIT);
        List<MinaNotice> list = minaNoticeMapper.selectList(new LambdaQueryWrapper<MinaNotice>()
                .select(MinaNotice::getNoticeId,
                        MinaNotice::getNoticeTitle,
                        MinaNotice::getNoticeType,
                        MinaNotice::getCoverImage,
                        MinaNotice::getShowTitle,
                        MinaNotice::getCreateTime)
                .eq(MinaNotice::getStatus, NOTICE_STATUS_NORMAL)
                .orderByDesc(MinaNotice::getCreateTime)
                .orderByDesc(MinaNotice::getNoticeId)
                .last("limit " + safeLimit));
        return list.stream().map(notice -> MinaNoticeItemResp.builder()
                .noticeId(notice.getNoticeId())
                .noticeTitle(notice.getNoticeTitle())
                .noticeType(notice.getNoticeType())
                .coverImage(notice.getCoverImage())
                .showTitle(notice.getShowTitle())
                .createTime(notice.getCreateTime())
                .build()).toList();
    }

    /**
     * 小程序公告详情（含正文，longblob 按 UTF-8 解码为 HTML 富文本）
     *
     * @param noticeId 公告ID
     * @return 公告详情
     */
    public MinaNoticeDetailResp getMinaNoticeDetail(Long noticeId) {
        MinaNotice notice = minaNoticeMapper.selectById(noticeId);
        if (notice == null || !NOTICE_STATUS_NORMAL.equals(notice.getStatus())) {
            throw new ServiceException("公告不存在或已关闭");
        }
        return toNoticeDetailResp(notice);
    }

    /**
     * 小程序「关于我们」：按「标题 AboutUs + 类型 2（公告）+ 正常状态」精确取一条，
     * 正文 longblob 按 UTF-8 解码为 HTML 富文本，小程序端用 rich-text 渲染。
     *
     * <p>取最新一条（create_time / notice_id 倒序），避免后台误建多条时取到旧内容。</p>
     *
     * @return 关于我们内容
     */
    public MinaNoticeDetailResp getAboutUsNotice() {
        List<MinaNotice> notices = minaNoticeMapper.selectList(new LambdaQueryWrapper<MinaNotice>()
                .eq(MinaNotice::getNoticeTitle, NOTICE_TITLE_ABOUT_US)
                .eq(MinaNotice::getNoticeType, NOTICE_TYPE_ABOUT_US)
                .eq(MinaNotice::getStatus, NOTICE_STATUS_NORMAL)
                .orderByDesc(MinaNotice::getCreateTime)
                .orderByDesc(MinaNotice::getNoticeId)
                .last("limit 1"));
        if (notices.isEmpty()) {
            throw new ServiceException("关于我们内容暂未配置");
        }
        return toNoticeDetailResp(notices.get(0));
    }

    /** 公告实体 -> 详情响应（longblob 正文按 UTF-8 解码为 HTML） */
    private MinaNoticeDetailResp toNoticeDetailResp(MinaNotice notice) {
        String content = "";
        if (notice.getNoticeContent() != null) {
            content = new String(notice.getNoticeContent(), StandardCharsets.UTF_8);
        }
        return MinaNoticeDetailResp.builder()
                .noticeId(notice.getNoticeId())
                .noticeTitle(notice.getNoticeTitle())
                .noticeType(notice.getNoticeType())
                .noticeContent(content)
                .createTime(notice.getCreateTime())
                .build();
    }
}
