package com.amy.sunpalaceartspace.domain.resp.mina;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * @ClassName MinaProjectReservationInfo
 * @Description TODO
 * @Author fantasyfan
 * @Date 2026-09-20 00:21
 */
@Data
@Builder
public class MinaProjectReservationInfoResp {
    /** 预约须知（富文本） */
    private String reservationNotes;
    /** 预约人数（每个时间段可预约的人数） */
    private Integer reservationCount;

    private List<ReservationDetails> reservationDetails;

    @Data
    @Builder
    public static class ReservationDetails{
        /** 预约日期 **/
        private String reservationDate;
        /** 各时间段预约信息 **/
        private List<ReservationTimeDetails> reservationTimeDetails;
    }

    @Data
    @Builder
    public static class ReservationTimeDetails {
        /** 预约时间段 **/
        private String reservationTime;
        /** 剩余预约号数 **/
        private Integer remainingReservationCount;
        /** 预约状态 **/
        private Integer reservationStatus;
    }
}
