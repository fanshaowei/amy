-- 1:抢到资格  0:名额不足  2:重复预约  -1:活动不存在

local stockKey = KEYS[1]
local userKey = KEYS[2]

local reservationNum = ARGV[1]
local reservationUserCount = tonumber(ARGV[2])
local expireSeconds = ARGV[3]

-- 兜底：人数非法（nil / 0 / 负数）时按 1 人处理，避免出现「不扣库存」或「反向加库存」
if reservationUserCount == nil or reservationUserCount < 1 then
    reservationUserCount = 1
end


-- 用户是否已经预约
local oldReservationId = redis.call('GET', userKey)
if oldReservationId then
    return 2
end

-- 查询剩余预约资格
local stock = redis.call('GET', stockKey)
if not stock then
    return -1
end

stock = tonumber(stock)

-- 名额不足（含库存为 0）：剩余不足以覆盖本次总人数
if stock < reservationUserCount then
    return 0
end

-- 扣减资格：按「预约人 + 随行」的总人数扣，不能按订单条数扣
redis.call(
    'DECRBY',
    stockKey,
    reservationUserCount
)

-- 写入用户预约记录
redis.call(
    'SET',
    userKey,
    reservationNum,
    'EX',
    expireSeconds
)

return 1
