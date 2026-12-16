# UNIFIED-STATIC-FIX-002

Parent 980d23b541820f5dda2d3013fd75ada255665779. Android PASS 49786088590; Detekt FAIL 49786088700 (complexity +2, magic +13, functions +1). Extract JPEG parser with named byte constants and helper predicates; remove redundant WebP state (chunkCount already enforces first/unique VP8X). Preserve structural checks and public API. No suppression or budget changes. New Android/Detekt pending; remaining debt possible. No main merge.
