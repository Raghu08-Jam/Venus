local currentKey = KEYS[1]
local previousKey = KEYS[2]

local maxRequests = tonumber(ARGV[1])
local windowMs = tonumber(ARGV[2])
local elapsedMs = tonumber(ARGV[3])

local currentCount = tonumber(redis.call('GET', currentKey)) or '0'
local previousCount = tonumber(redis.call('GET', previousKey)) or '0'

local overlapRatio = (windowMs - elapsedMs) / windowMs
local estimated = (previousCount * overlapRatio) + currentCount

if (estimated + 1) > maxRequests then
    local retryAfterMs
    if currentCount < maxRequests and previousCount > 0 then
        local excess = estimated + 1 - maxRequests
        retryAfterMs = math.ceil((excess / previousCount) * windowMs)
        if retryAfterMs > (windowMs - elapsedMs) then
            retryAfterMs = windowMs - elapsedMs
        end
    else
        retryAfterMs = windowMs - elapsedMs
    end
    if retryAfterMs < 1 then
        retryAfterMs = 1
    end
    return {0, retryAfterMs}
end

local newCurrentCount = tonumber(redis.call('INCR', currentKey))
if newCurrentCount == 1 then
    redis.call('PEXPIRE', currentKey, (windowMs * 2))
end

local remaining = math.floor(maxRequests - (estimated + 1))
if remaining < 0 then
    remaining = 0
end
return {1, remaining}

