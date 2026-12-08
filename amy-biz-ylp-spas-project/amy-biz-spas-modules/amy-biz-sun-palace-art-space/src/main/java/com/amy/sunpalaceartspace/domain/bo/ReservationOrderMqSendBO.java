package com.amy.sunpalaceartspace.domain.bo;

import com.amy.common.mq.bo.AmyMqProducerBO;
import com.amy.sunpalaceartspace.domain.req.FollowerReq;
import com.amy.sunpalaceartspace.enums.IdType;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.IOException;
import java.util.Date;
import java.util.List;

/**
 * @ClassName ReservationOrderMqSendBO
 * @Description TODO
 * @Author fantasyfan
 * @Date 2026-09-27 12:04
 */
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Data
public class ReservationOrderMqSendBO extends AmyMqProducerBO {
    private Long reservationMessageId;

    private Long projectId;
    private String name;
    private String phone;
    /** 证件类型编码（1~5）。反序列化兼容发布窗口内仍在途的老消息（中文名/枚举名/数字串）。 */
    @JsonDeserialize(using = IdTypeCodeDeserializer.class)
    private Integer idType;
    private String idNum;
    private Integer guestsNum;
    private Date reservationTime;
    private List<FollowerReq> compUsers;

    private Long reservationOrderId;
    private String reservationNum;
    private Long reservationUserId;

    /**
     * 老消息里 idType 是中文名（"身份证"），新消息是数字（1）。
     * 发布窗口内两种消息可能同时在队列里，统一在这里归一化成数字编码，
     * 避免消费端 JsonProcessingException 直接进死信。
     */
    public static class IdTypeCodeDeserializer extends JsonDeserializer<Integer> {
        @Override
        public Integer deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            JsonNode node = parser.readValueAsTree();
            if (node == null || node.isNull()) {
                return null;
            }
            if (node.isNumber()) {
                return node.intValue();
            }
            String text = node.asText().trim();
            if (text.matches("\\d+")) {
                return Integer.parseInt(text);
            }
            IdType idType = IdType.deserialize(text);
            return idType == null ? null : idType.getType();
        }
    }
}
