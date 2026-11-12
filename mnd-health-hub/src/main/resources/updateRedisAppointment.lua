local key = KEYS[1]
local decrement = tonumber(ARGV[1]) or 1
local actualCount = redis.call("hget", key, "actualCount")
local actualLimit = redis.call("hget", key, "actualLimit")

if actualCount == false or actualLimit == false then
	return -1
end

actualCount = tonumber(actualCount)
actualLimit = tonumber(actualLimit)

if actualCount < actualLimit then
	redis.call("hincrby", key, "actualCount", decrement)
	return 1
else
	return 0
end
