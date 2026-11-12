local key = KEYS[1]
local decrement = tonumber(ARGV[1]) or 1
local actualCount = tonumber(redis.call("hget", key, "actualCount") or "0")

-- 计数已为 0（或 key 不存在）时无需回滚，直接返回 0，保证幂等
if actualCount <= 0 then
	return 0
end

-- 回滚是「归还名额」，必须做减法；避免减成负数
if actualCount < decrement then
	decrement = actualCount
end

redis.call("hincrby", key, "actualCount", -decrement)
return 1
