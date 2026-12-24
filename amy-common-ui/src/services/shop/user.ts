import {fetchData, fetchPage, postBody, postQuery} from '@/services/shop/common';
import type {PageResult} from '@/services/shop/common';

/** 默认收货地址（对齐原版 getDetail 的 user_address 关联 / UserAddress::$json region_names） */
export interface UserAddressInfo {
    consignee?: string;
    mobile?: string;
    email?: string;
    address?: string;
    regionNames?: string[];
}

/** 会员列表记录 */
export interface UserRecord {
    userId: number;
    username: string;
    nickname: string;
    avatar: string;
    mobile: string;
    email: string;
    rankId: number;
    rankName: string;
    rankLogo: string;
    points: number;
    growthPoints?: number;
    balance: number;
    frozenBalance: number;
    orderCount: number;
    orderAmount: number;
    regTime: number;
    status: number;
    fromTag: number;
    fromTagName: string;
    isCompanyAuth: number;
    wechatImg?: string;
    birthday?: string;
    userAddress?: UserAddressInfo;
}

export interface UserListParams extends Record<string, unknown> {
    keyword?: string;
    fromTag?: number;
    rankId?: number;
    balance?: string;
    pointsGt?: string;
    pointsLt?: string;
    sortField?: string;
    sortOrder?: string;
    pageNum?: number;
    pageSize?: number;
}

export const listUsers = (params?: UserListParams) => fetchPage<UserRecord>('/shop/user/list', params);
export const getUser = (id: number) => fetchData<UserRecord>('/shop/user/detail', {id});
export const createUser = (data: Record<string, unknown>) => postBody<boolean>('/shop/user/create', data);
export const updateUser = (data: Record<string, unknown>) => postBody<boolean>('/shop/user/update', data);
export const updateUserField = (id: number, field: string, val: unknown) =>
    postQuery<boolean>('/shop/user/updateField', {id, field, val});
export const deleteUser = (id: number) => postQuery<boolean>('/shop/user/del', {id});
export const batchUser = (type: string, ids: number[], rankId?: number) =>
    postQuery<boolean>('/shop/user/batch', {type, ids: ids.join(','), rankId});
export const searchUsers = (keyword: string) =>
    fetchData<UserRecord[]>('/shop/user/search', {keyword});
/** 账目明细记录（对齐原版 AccountLog.vue 的 UserFundList） */
export interface FundLogRecord {
    logId: number;
    userId: number;
    changeTime: number;
    changeDesc: string;
    changeType: number;
    balance?: number;
    frozenBalance?: number;
    beforeFrozenBalance?: number;
    afterFrozenBalance?: number;
    newBalance?: number;
    newFrozenBalance?: number;
    afterBalance?: number;
    points?: number;
}

/** from_tag：1可用资金 2冻结资金 3成长积分 4消费积分 */
export interface FundLogParams extends Record<string, unknown> {
    id: number;
    page?: number;
    size?: number;
    from_tag?: number;
    keyword?: string;
    sort_field?: string;
    sort_order?: string;
}

export interface FundLogResult {
    user: UserRecord;
    records: FundLogRecord[];
    total: number;
}

/** 对齐原版 user/user/userFundDetail：返回 {user, records, total} 并支持四类账户分页/筛选/排序 */
export const fundDetail = (params: FundLogParams) =>
    fetchData<FundLogResult>('/shop/user/userFundDetail', params);
export interface FundManagementPayload {
    changeDesc: string;
    typeBalance?: number;
    balance?: number;
    typeFrozenBalance?: number;
    frozenBalance?: number;
    typePoints?: number;
    points?: number;
    typeGrowthPoints?: number;
    growthPoints?: number;
}
export const fundManagement = (id: number, payload: FundManagementPayload) =>
    postQuery<boolean>('/shop/user/fundManagement', {
        id,
        change_desc: payload.changeDesc,
        type_balance: payload.typeBalance,
        balance: payload.balance,
        type_frozen_balance: payload.typeFrozenBalance,
        frozen_balance: payload.frozenBalance,
        type_points: payload.typePoints,
        points: payload.points,
        type_growth_points: payload.typeGrowthPoints,
        growth_points: payload.growthPoints,
    });

/** 积分日志 */
export interface PointsLogRecord {
    logId: number;
    userId: number;
    points: number;
    changeTime: number;
    changeDesc: string;
    changeType: number;
}

export const listPointsLog = (params?: Record<string, unknown>) =>
    fetchPage<PointsLogRecord>('/shop/userPointsLog/list', params);
export const getUserPoints = (userId: number) => fetchData<number>('/shop/userPointsLog/getPoints', {userId});
export const deletePointsLog = (id: number) => postQuery<boolean>('/shop/userPointsLog/del', {id});
export const batchDeletePointsLog = (ids: number[]) =>
    postQuery<boolean>('/shop/userPointsLog/batch', {type: 'del', ids: ids.join(',')});

/** 会员等级 */
export interface UserRankRecord {
    rankId: number;
    rankName: string;
    minGrowthPoints: number;
    maxGrowthPoints: number;
    discount: number;
    showPrice: number;
    rankType: number;
    rankLogo: string;
    rankIco: string;
    rankBg: string;
    rankPoint: string;
    freeShipping: number;
    rankCardType: number;
    rights: string;
    rankLevel: string;
}

export const listUserRanks = (params?: Record<string, unknown>) =>
    fetchPage<UserRankRecord>('/shop/userRank/list', params);
export const getUserRank = (id: number) => fetchData<UserRankRecord>('/shop/userRank/detail', {id});
export const updateUserRank = (data: UserRankRecord) => postBody<boolean>('/shop/userRank/update', data);

/** 等级日志 */
export interface RankLogRecord {
    id: number;
    userId: number;
    rankId: number;
    rankType: number;
    rankName: string;
    changeTime: number;
    remark: string;
}
export const listRankLogs = (params?: Record<string, unknown>) =>
    fetchPage<RankLogRecord>('/shop/userRankLog/list', params);

/** 会员留言 */
export interface FeedbackRecord {
    id: number;
    parentId: number;
    userId: number;
    username: string;
    email: string;
    mobile: string;
    title: string;
    type: number;
    status: number;
    content: string;
    addTime: number;
    feedbackPics: string;
    productId: number;
    orderId: number;
    complaintInfo: string;
    shopId: number;
}
export const listFeedbacks = (params?: Record<string, unknown>) =>
    fetchPage<FeedbackRecord>('/shop/feedback/list', params);
export const getFeedback = (id: number) => fetchData<FeedbackRecord>('/shop/feedback/detail', {id});
export const createFeedback = (data: Record<string, unknown>) => postBody<boolean>('/shop/feedback/create', data);
export const updateFeedback = (data: Record<string, unknown>) => postBody<boolean>('/shop/feedback/update', data);
export const deleteFeedback = (id: number) => postQuery<boolean>('/shop/feedback/del', {id});
export const batchDeleteFeedback = (ids: number[]) =>
    postQuery<boolean>('/shop/feedback/batch', {type: 'del', ids: ids.join(',')});

/** 站内信 */
export interface MessageLogRecord {
    messageLogId: number;
    messageType: number;
    sendUserType: number;
    userIds: string;
    userRank: number;
    messageTitle: string;
    messageContent: string;
    messageLink: string;
    sendTime: number;
    isRecall: number;
}
export const listMessageLogs = (params?: Record<string, unknown>) =>
    fetchPage<MessageLogRecord>('/shop/userMessageLog/list', params);
export const getMessageLog = (id: number) => fetchData<MessageLogRecord>('/shop/userMessageLog/detail', {id});
export const createMessageLog = (data: Record<string, unknown>) => postBody<boolean>('/shop/userMessageLog/create', data);
export const updateMessageLog = (data: Record<string, unknown>) => postBody<boolean>('/shop/userMessageLog/update', data);
export const recallMessageLog = (id: number) => postQuery<boolean>('/shop/userMessageLog/recall', {id});
export const deleteMessageLog = (id: number) => postQuery<boolean>('/shop/userMessageLog/del', {id});
export const batchDeleteMessageLogs = (ids: number[]) =>
    postQuery<boolean>('/shop/userMessageLog/batch', {type: 'del', ids: ids.join(',')});

/** 企业认证 */
export interface UserCompanyRecord {
    id: number;
    userId: number;
    type: number;
    contactName: string;
    contactMobile: string;
    companyName: string;
    companyData: string;
    status: number;
    auditRemark: string;
    auditTime: number;
    addTime: number;
}
export const listCompanies = (params?: Record<string, unknown>) =>
    fetchPage<UserCompanyRecord>('/shop/userCompany/list', params);
export const getCompany = (id: number) => fetchData<UserCompanyRecord>('/shop/userCompany/detail', {id});
export const auditCompany = (id: number, status: number, auditRemark: string) =>
    postQuery<boolean>('/shop/userCompany/audit', {id, status, auditRemark});
export const deleteCompany = (id: number) => postQuery<boolean>('/shop/userCompany/del', {id});
