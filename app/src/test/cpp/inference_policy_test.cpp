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
    std::cout << "15 native policy assertions passed\n";
}
