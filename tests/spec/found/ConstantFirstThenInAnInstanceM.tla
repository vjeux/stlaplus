---- MODULE ConstantFirstThenInAnInstanceM ----
EXTENDS Integers
CONSTANTS K, Op(_, _)
Is(v) == v = K
Not(v) == ~(K = v) /\ v # K
Pick(v) == IF K = 7 THEN K ELSE v
Bare == K
Row == <<K, [k |-> K, l |-> 1].k, [i \in 1..2 |-> K][2]>>
Calls(v) == Op(v, K) + Op(K, 1)
All(v) == <<Is(v), Not(v), Pick(v), Bare, Row, Calls(v), v < K, \E i \in 1..3 : i = K, CASE K = 7 -> "seven" [] K # 7 -> "other">>
====
