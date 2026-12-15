package com.venus.core.ratelimit;

import com.venus.core.fingerprint.FingerprintType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RateLimitPolicyResolver {

    private record PolicyKey(String routeId, FingerprintType fingerprintType) {
    }
    private final Map<PolicyKey, RateLimitPolicy> policies;
    private final Map<FingerprintType, RateLimitPolicy> defaultPolicies;

    public RateLimitPolicyResolver(List<RateLimitPolicy> policies, Map<FingerprintType, RateLimitPolicy> defaultPolicies) {
        if(policies == null) {
            throw new IllegalArgumentException("Policies list cannot be null");
        }
        if (defaultPolicies == null) {
            throw new IllegalArgumentException("Default polices cannot be null");
        }
        Map<FingerprintType, RateLimitPolicy> defaultPoliciesMap = new HashMap<>();
        for (FingerprintType type : FingerprintType.values()) {
            if (defaultPolicies.get(type) == null) {
                throw new IllegalArgumentException("Default policy for fingerprint type " + type + " is null");
            }
            RateLimitPolicy defaultPolicy = defaultPolicies.get(type);
            if (defaultPolicy.fingerprintType() != type) {
                throw new IllegalArgumentException("Default policy for fingerprint type " + type + " has mismatched fingerprint type: " + defaultPolicy.fingerprintType());
            }
            defaultPoliciesMap.put(type, defaultPolicy);
        }
        Map<PolicyKey, RateLimitPolicy> map = new HashMap<>();
        for (RateLimitPolicy policy : policies) {
            if (policy == null) {
                throw new IllegalArgumentException("null policy found in the list of policies! recheck the policies list");
            }
            PolicyKey key = new PolicyKey(policy.routeId(), policy.fingerprintType());
            if (map.put(key, policy) != null) {
                throw new IllegalArgumentException("Duplicate policy found for routeId: " + policy.routeId() + " and fingerprintType: " + policy.fingerprintType());
            }
        }
        this.policies = Map.copyOf(map);
        this.defaultPolicies = Map.copyOf(defaultPoliciesMap);
    }

    public RateLimitPolicy resolve(String routeId, FingerprintType fingerprintType) {
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("routeId cannot be null or blank");
        }
        if (fingerprintType == null) {
            throw new IllegalArgumentException("fingerprintType cannot be null");
        }
        RateLimitPolicy policy = policies.get(new PolicyKey(routeId, fingerprintType));
        if (policy != null) {
            return policy;
        }
        policy = defaultPolicies.get(fingerprintType);
        return new RateLimitPolicy(routeId, fingerprintType, policy.maxRequests(), policy.window());
    }
}
