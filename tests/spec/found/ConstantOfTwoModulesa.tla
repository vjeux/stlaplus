---- MODULE ConstantOfTwoModulesa ----
EXTENDS Integers
CONSTANT K
Row(x) == LET y == x + 1 IN <<y, <<K, 1>>, <<<<K, <<K, "s">>>>, <<>>>>, \E i \in 1..9 : i = K, x = K, {K, 1}, [a |-> K, b |-> x], K \in {2, 3}>>
At(q, x) == LET y == x + 1 IN <<y, q[K], q[K] + y, q[K + 1], q[K] = q[K + 1], K + x, x < K, q[K] \in {q[1], q[2]}>>
====
