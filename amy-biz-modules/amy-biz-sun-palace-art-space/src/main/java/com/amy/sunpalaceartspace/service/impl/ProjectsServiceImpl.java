package com.amy.sunpalaceartspace.service.impl;

import com.amy.common.core.utils.DateUtils;
import com.amy.common.log.diff.LogDiffHolder;
import com.amy.common.log.diff.OperateDiff;
import com.amy.common.security.utils.SecurityUtils;
import com.amy.sunpalaceartspace.domain.entity.ProjectReservationConfig;
import com.amy.sunpalaceartspace.domain.entity.Projects;
import com.amy.sunpalaceartspace.domain.vo.ManualOrderProjectOptionsVO;
import com.amy.sunpalaceartspace.enums.ProjectStatus;
import com.amy.sunpalaceartspace.mapper.ProjectReservationConfigMapper;
import com.amy.sunpalaceartspace.mapper.ProjectsMapper;
import com.amy.sunpalaceartspace.service.IProjectsService;
import com.amy.sunpalaceartspace.utils.DateRangeParamUtils;
import com.amy.sunpalaceartspace.utils.FileUrlNormalizer;
import com.amy.sunpalaceartspace.utils.ReservationUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * 项目管理 服务层实现（MyBatis-Plus 模式）
 *
 * <p>新增项目时会自动按项目的开放时段生成一套【默认全部可预约】的时段配置
 * （见 {@link #initReservationTimeConfig(Projects)}），便于后台直接逐条改为不可预约。</p>
 *
 * @author amy
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class ProjectsServiceImpl extends ServiceImpl<ProjectsMapper, Projects> implements IProjectsService
{
    /**
     * 时段配置写入（直接注入 Mapper，<b>不要改成注入 IProjectReservationConfigService</b>）：
     * ProjectReservationConfigServiceImpl → ReservationRulesService → IProjectsService(本类)，
     * 构造器注入会形成循环依赖，启动直接 BeanCurrentlyInCreationException。
     */
    private final ProjectReservationConfigMapper projectReservationConfigMapper;
    private final ReservationUtil reservationUtil;

    @Override
    public IPage<Projects> selectProjectsList(Page<Projects> page, Projects projects) {
        DateRangeParamUtils.normalize(projects);
        return baseMapper.selectProjectsList(page, projects);
    }

    @Override
    public List<Projects> selectProjectsExportList(Projects projects) {
        DateRangeParamUtils.normalize(projects);
        return baseMapper.selectProjectsExportList(projects);
    }

    /**
     * 项目写入前的文件地址归一化：封面只存资源 key，富文本里的 &lt;img src&gt; 逐个归一化。
     *
     * <p>编辑表单可能不提交封面字段，此时必须保持 null，让 MyBatis-Plus 的 updateById
     * 跳过该列；强行 set 空串会把已有封面清空。富文本为 null 时同理原样返回。</p>
     */
    private void normalizeFileFields(Projects projects) {
        if (projects == null) {
            return;
        }
        if (StringUtils.hasText(projects.getCoverArtUrl())) {
            String key = FileUrlNormalizer.normalize(projects.getCoverArtUrl());
            projects.setCoverArtUrl(StringUtils.hasText(key) ? key : null);
        }
        projects.setReservationNotes(FileUrlNormalizer.normalizeHtml(projects.getReservationNotes()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveProjects(Projects projects) {
        normalizeFileFields(projects);
        if (projects.getStatus() == null)
        {
            projects.setStatus(ProjectStatus.NORMAL.getCode());
        }
        projects.setCreateTime(DateUtils.getNowDate());
        boolean ok = save(projects);
        if (ok)
        {
            // projectId 由 MP 自增主键回填，此时已可用
            initReservationTimeConfig(projects);
        }
        return ok;
    }

    /**
     * 新增项目后，按项目的开放时段生成一套默认配置，每个时段一条、全部「可预约」。
     *
     * <p>配置<b>不区分日期</b>，对该项目每一天都生效；
     * 每段为左闭右开 {@code [本段起点, 下一段起点)}，最后一段的结束时间取项目的 reservationEndTime。</p>
     *
     * <p>幂等：该项目若已存在配置则直接跳过，不覆盖人工调整过的结果。<br>
     * 失败不影响项目本身入库（这里只在事务内记日志，由调用方决定是否回滚）。</p>
     *
     * @param project 已入库且带 projectId 的项目
     */
    private void initReservationTimeConfig(Projects project) {
        Long projectId = project.getProjectId();
        String startTime = project.getReservationStartTime();
        String endTime = project.getReservationEndTime();
        Integer interval = project.getReservationIntervalSecond();
        if (projectId == null) {
            return;
        }
        if (startTime == null || endTime == null || interval == null || interval <= 0) {
            log.warn("项目缺少预约时段参数，跳过时段配置初始化: projectId:{}, startTime:{}, endTime:{}, interval:{}",
                    projectId, startTime, endTime, interval);
            return;
        }

        List<String> times;
        try {
            times = reservationUtil.extractReservationTimes(startTime, endTime, interval);
        }
        catch (Exception e) {
            log.error("提取项目预约时段失败，跳过配置初始化: projectId:{}", projectId, e);
            return;
        }
        if (times.isEmpty()) {
            return;
        }

        Date now = DateUtils.getNowDate();
        String createBy = project.getCreateBy() == null ? "system" : project.getCreateBy();
        List<ProjectReservationConfig> configs = new ArrayList<>(times.size());
        for (int i = 0; i < times.size(); i++) {
            String slotStart = times.get(i);
            // 最后一段没有「下一段」，用项目结束时间收尾
            String slotEnd = (i + 1 < times.size()) ? times.get(i + 1) : endTime;
            // HH:mm:ss 定长零填充，字典序即时间序；end <= start 会撞表的 CHECK 约束，直接跳过
            if (slotEnd.compareTo(slotStart) <= 0) {
                continue;
            }
            ProjectReservationConfig config = new ProjectReservationConfig();
            config.setProjectId(projectId);
            config.setStartTime(slotStart);
            config.setEndTime(slotEnd);
            config.setReservationEnabled(Boolean.TRUE);
            config.setCreateBy(createBy);
            config.setCreateTime(now);
            configs.add(config);
        }
        if (configs.isEmpty()) {
            return;
        }
        // 一次网络往返写完（单条多值 insert）；insertBatch 要求入参非空，上面已保证
        projectReservationConfigMapper.insertBatch(configs);
        log.info("项目时段配置初始化完成: projectId:{}, 时段数:{}", projectId, configs.size());
    }

    @Transactional
    @Override
    public boolean updateProjects(Projects projects) {
        normalizeFileFields(projects);
        Projects record = this.selectProjectById(projects.getProjectId());
        String oldReservationStartTime = record.getReservationStartTime();
        String oldReservationEndTime = record.getReservationEndTime();
        Integer oldReservationIntervalSecond = record.getReservationIntervalSecond();

        projects.setUpdateBy(SecurityUtils.getUsername());
        projects.setUpdateTime(DateUtils.getNowDate());
        boolean b = updateById(projects);

        if(b) {
            // 记录字段级变更差异，供操作日志「变更对比」展示（失败不影响业务）
            recordUpdateDiff(record, projects);
            // 用值比较（Objects.equals）判断时段参数是否真的变了：
            // 原代码用 `!=` 做 String 引用比较，内容相同但引用不同的字符串会误判为「已修改」，
            // 在硬删除场景下会误删全部配置，必须改成值比较。
            boolean timeOrIntervalChanged =
                    !Objects.equals(oldReservationStartTime, projects.getReservationStartTime())
                            || !Objects.equals(oldReservationEndTime, projects.getReservationEndTime())
                            || !Objects.equals(oldReservationIntervalSecond, projects.getReservationIntervalSecond());
            if (timeOrIntervalChanged) {
                log.warn("项目预约时段参数已修改，将硬删除原有配置并按新参数重建: projectId:{}, startTime:{}, endTime:{}, interval:{}",
                        projects.getProjectId(), projects.getReservationStartTime(), projects.getReservationEndTime(),
                        projects.getReservationIntervalSecond());
                int count = projectReservationConfigMapper.hardDeleteByProjectId(projects.getProjectId());
                log.info("硬删除原有项目预约配置记录条数: {}", count);
                initReservationTimeConfig(projects);
            }
        }

        return b;
    }

    @Override
    public boolean removeProjectsByIds(Long[] projectIds) {
        return removeByIds(Arrays.asList(projectIds));
    }

    @Override
    public Projects selectProjectById(Long projectId) {
        LambdaQueryWrapper<Projects> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(Projects::getProjectId, projectId);
        return this.baseMapper.selectOne(lambdaQueryWrapper);
    }

    /**
     * 记录项目修改的字段级变更差异（LogDiffHolder → LogAspect → sys_oper_log.oper_param）。
     *
     * <p>新值为 null 表示表单未提交该字段（updateById 会跳过 null 列），视为未修改不记录；
     * 任何异常仅记 warn 日志，不影响业务更新本身。</p>
     */
    private void recordUpdateDiff(Projects before, Projects after) {
        try {
            if (before == null || after == null) {
                return;
            }
            OperateDiff diff = OperateDiff.of(before.getProjectName())
                    .addIfChanged("projectName", "项目名称", before.getProjectName(), after.getProjectName(), OperateDiff.TYPE_TEXT)
                    .addIfChanged("coverArtUrl", "封面图", before.getCoverArtUrl(), after.getCoverArtUrl(), OperateDiff.TYPE_TEXT)
                    .addIfChanged("status", "展示状态", before.getStatus(), after.getStatus(),
                            projectStatusText(before.getStatus()), projectStatusText(after.getStatus()), OperateDiff.TYPE_BOOL)
                    .addIfChanged("sort", "排序", before.getSort(), after.getSort(), OperateDiff.TYPE_NUMBER)
                    .addIfChanged("cutOffTime", "预约截止", before.getCutOffTime(), after.getCutOffTime(), OperateDiff.TYPE_TIME)
                    .addIfChanged("reservationStartTime", "开始时间", before.getReservationStartTime(),
                            after.getReservationStartTime(), OperateDiff.TYPE_TIME)
                    .addIfChanged("reservationEndTime", "结束时间", before.getReservationEndTime(),
                            after.getReservationEndTime(), OperateDiff.TYPE_TIME)
                    .addIfChanged("reservationIntervalSecond", "预约间隔", before.getReservationIntervalSecond(),
                            after.getReservationIntervalSecond(),
                            minuteText(before.getReservationIntervalSecond()), minuteText(after.getReservationIntervalSecond()),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("reservationStaySecond", "停留时长", before.getReservationStaySecond(),
                            after.getReservationStaySecond(),
                            secondText(before.getReservationStaySecond()), secondText(after.getReservationStaySecond()),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("reservationCount", "时段人数", before.getReservationCount(), after.getReservationCount(),
                            unitText(before.getReservationCount(), "人"), unitText(after.getReservationCount(), "人"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("travelerCount", "随行人数", before.getTravelerCount(), after.getTravelerCount(),
                            unitText(before.getTravelerCount(), "人"), unitText(after.getTravelerCount(), "人"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("advanceReservationDays", "提前天数", before.getAdvanceReservationDays(),
                            after.getAdvanceReservationDays(),
                            unitText(before.getAdvanceReservationDays(), "天"), unitText(after.getAdvanceReservationDays(), "天"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("maxMonthlyReservationCount", "每月最多预约", before.getMaxMonthlyReservationCount(),
                            after.getMaxMonthlyReservationCount(),
                            unitText(before.getMaxMonthlyReservationCount(), "次"), unitText(after.getMaxMonthlyReservationCount(), "次"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("maxMonthlyCancellationCount", "每月取消限制", before.getMaxMonthlyCancellationCount(),
                            after.getMaxMonthlyCancellationCount(),
                            unitText(before.getMaxMonthlyCancellationCount(), "次"), unitText(after.getMaxMonthlyCancellationCount(), "次"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("reservationFrequencyDays", "预约频率限制", before.getReservationFrequencyDays(),
                            after.getReservationFrequencyDays(),
                            unitText(before.getReservationFrequencyDays(), "天"), unitText(after.getReservationFrequencyDays(), "天"),
                            OperateDiff.TYPE_NUMBER)
                    .addIfChanged("reservationNotes", "预约须知", before.getReservationNotes(), after.getReservationNotes(),
                            stripHtml(before.getReservationNotes()), stripHtml(after.getReservationNotes()), OperateDiff.TYPE_RICH);
            if (!diff.isEmpty()) {
                LogDiffHolder.set(diff);
            }
        } catch (Exception e) {
            log.warn("记录项目变更差异失败: projectId:{}", after != null ? after.getProjectId() : null, e);
        }
    }

    /** 项目状态展示文案（1=正常→展示，其余→隐藏） */
    private String projectStatusText(String status) {
        return ProjectStatus.NORMAL.getCode().equals(status) ? "展示" : "隐藏";
    }

    private String minuteText(Integer second) {
        return second == null ? null : second / 60 + " 分钟";
    }

    private String secondText(Integer second) {
        return second == null ? null : second + " 秒";
    }

    private String unitText(Integer value, String unit) {
        return value == null ? null : value + " " + unit;
    }

    /** 富文本剔除 HTML 标签后用于差异展示 */
    private String stripHtml(String html) {
        if (!StringUtils.hasText(html)) {
            return html;
        }
        return html.replaceAll("<[^>]+>", "").replace("&nbsp;", " ").trim();
    }

    @Override
    public ManualOrderProjectOptionsVO getManualGenerateOrderProjectOption() {
        List<Projects> projects = this.lambdaQuery()
                .eq(Projects::getStatus, ProjectStatus.NORMAL.getCode())
                .orderByAsc(Projects::getSort)
                .list();

        List<ManualOrderProjectOptionsVO.ProjectOption> options = new ArrayList<>(projects.size());
        for (Projects project : projects) {
            ManualOrderProjectOptionsVO.ProjectOption option = new ManualOrderProjectOptionsVO.ProjectOption();
            option.setProjectId(project.getProjectId());
            option.setProjectName(project.getProjectName());
            option.setTravelerCount(project.getTravelerCount());
            option.setReservationStartTime(project.getReservationStartTime());
            option.setReservationEndTime(project.getReservationEndTime());
            option.setTimeSlots(loadTimeSlots(project.getProjectId()));
            options.add(option);
        }

        ManualOrderProjectOptionsVO vo = new ManualOrderProjectOptionsVO();
        vo.setProjects(options);
        return vo;
    }

    private List<String> loadTimeSlots(Long projectId) {
        LambdaQueryWrapper<ProjectReservationConfig> lambdaQueryWrapper = new LambdaQueryWrapper<>();
        lambdaQueryWrapper.eq(ProjectReservationConfig::getProjectId, projectId)
                .eq(ProjectReservationConfig::getReservationEnabled, Boolean.TRUE)
                .orderByAsc(ProjectReservationConfig::getStartTime);

        return projectReservationConfigMapper.selectList(lambdaQueryWrapper)
                .stream()
                .map(ProjectReservationConfig::getStartTime)
                .filter(StringUtils::hasText)
                .distinct()
                .toList();
    }

}
