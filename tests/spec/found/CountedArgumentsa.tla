---- MODULE CountedArgumentsa ----
EXTENDS Integers
CONSTANT K
H(q) == <<q[K], q[K] = K, K, q[K + 1]>>
====
