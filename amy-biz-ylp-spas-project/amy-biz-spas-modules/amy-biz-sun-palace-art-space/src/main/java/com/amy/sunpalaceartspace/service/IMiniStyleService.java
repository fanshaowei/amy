package com.amy.sunpalaceartspace.service;

import com.amy.sunpalaceartspace.domain.req.MinaAppStyleReq;
import com.amy.sunpalaceartspace.domain.resp.mina.MinaAppStyleResp;

/**
 * 小程序主题配置读取
 *
 * @author amy
 */
public interface IMiniStyleService {
    /** 读取 spas.mini.style；配置缺失或非法时返回内建默认值 */
    MinaAppStyleResp getStyle();

    /** 保存主题配置到 sys_config（存在则更新，不存在则新增） */
    void saveStyle(MinaAppStyleReq req);
}
