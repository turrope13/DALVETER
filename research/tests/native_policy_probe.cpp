#include "inference_policy.h"
#include <algorithm>
#include <cassert>
#include <cmath>
#include <cstdint>
#include <iostream>
#include <limits>
#include <random>
#include <vector>

static int reference(const std::vector<float>& logits, const std::vector<int32_t>& recent, float penalty) {
    int best = -1;
    float score = -std::numeric_limits<float>::infinity();
    for (size_t i = 0; i < logits.size(); ++i) {
        float value = logits[i];
        if (!std::isfinite(value)) continue;
        if (std::find(recent.begin(), recent.end(), static_cast<int32_t>(i)) != recent.end()) {
            value = value > 0.0f ? value / penalty : value * penalty;
        }
        if (std::isfinite(value) && value > score) {
            best = static_cast<int>(i);
            score = value;
        }
    }
    return best;
}
int main() {
    std::mt19937 rng(20261215);
    std::uniform_int_distribution<int> count(1, 128), value(-100, 100), token(-3, 130);
    for (int trial = 0; trial < 10000; ++trial) {
        std::vector<float> logits(static_cast<size_t>(count(rng)));
        for (auto& v : logits) v = static_cast<float>(value(rng));
        std::vector<int32_t> recent(static_cast<size_t>(count(rng)));
        for (auto& v : recent) v = token(rng);
        float penalty = 1.0f + static_cast<float>(trial % 10) / 5.0f;
        if (trial % 7 == 0) logits[0] = std::numeric_limits<float>::quiet_NaN();
        if (trial % 13 == 0) logits.back() = std::numeric_limits<float>::infinity();
        assert(dikora::best_token(logits.data(), static_cast<int>(logits.size()), recent, penalty) ==
               reference(logits, recent, penalty));
    }
    constexpr int max = std::numeric_limits<int>::max();
    assert(dikora::valid_batch(max, max, 0, max));
    assert(!dikora::valid_batch(max, max, 1, max));
    assert(!dikora::valid_batch(1, 1, max, max));
    assert(!dikora::valid_batch(1, 1, 0, 0));
    assert(!dikora::valid_batch(1, -1, 0, max));
    float score = 1.0f;
    assert(dikora::best_token(&score, 1, {}, std::numeric_limits<float>::infinity()) == -1);
    assert(dikora::best_token(&score, 1, {}, 0.5f) == -1);
    assert(dikora::valid_eval_input(dikora::max_context_tokens, max));
    assert(!dikora::valid_eval_input(max, max));
    assert(!dikora::valid_eval_input(dikora::max_context_tokens, dikora::max_context_tokens - 1));
    assert(!dikora::valid_eval_input(1, -1));
    std::cout << "10000 deterministic randomized cases and 11 boundary assertions passed\n";
}
