#include "inference_policy.h"
#include <cassert>
#include <iostream>
int main() {
    using namespace dikora;
    assert(valid_batch(4,4,0,4));
    assert(!valid_batch(5,4,0,8));
    assert(!valid_batch(1,1,4,4));
    assert(!valid_batch(1,1,-1,4));
    assert(!valid_batch(0,4,0,4));
    assert(bounded_batch(1024)==256 && bounded_batch(128)==128 && bounded_batch(0)==0);
    assert(valid_batch(256,800,0,1024) && valid_batch(256,800,256,1024) && valid_batch(256,800,512,1024));
    assert(!valid_batch(256,800,1024,1024));
    assert(!valid_token(-1,4) && !valid_token(4,4) && valid_token(3,4));
    const float logits[] = {4.0f, 3.0f, -2.0f};
    assert(best_token(logits,3,{0,0,0},1.2f)==0);
    assert(best_token(logits,3,{0},2.0f)==1);
    assert(logits[0]==4.0f);
    const float invalid[] = {NAN, INFINITY, -INFINITY};
    assert(best_token(invalid,3,{},1.15f)==-1);
    assert(best_token(nullptr,3,{},1.15f)==-1);
    DecodeWalk walk{0, 1024, false};
    int remaining = 800;
    const int batch = bounded_batch(1024);
    int slices = 0;
    while (remaining > 0) {
        const int chunk = next_decode_chunk(remaining, batch);
        assert(apply_decode_chunk(walk, chunk, 800, true) == DecodeStep::OK);
        remaining -= chunk;
        slices++;
    }
    assert(slices == 4 && walk.consumed == 800 && !walk.failed);
    DecodeWalk poisoned{512, 1024, false};
    assert(apply_decode_chunk(poisoned, 256, 800, false) == DecodeStep::FAILED);
    assert(poisoned.failed && poisoned.consumed == 512);
    assert(apply_decode_chunk(poisoned, 32, 800, true) == DecodeStep::REJECTED);
    assert(poisoned.consumed == 512);
    DecodeWalk tight{1000, 1024, false};
    assert(apply_decode_chunk(tight, 256, 800, true) == DecodeStep::REJECTED);
    assert(tight.consumed == 1000 && !tight.failed);
    std::cout << "19 native policy assertions passed\n";
}
