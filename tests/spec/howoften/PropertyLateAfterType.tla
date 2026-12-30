---- MODULE PropertyLateAfterType ----
\* Four ways side by side. On one of them the next-state relation fails with 1 + "x", and on another one a temporal property is violated some ten steps later, which a worker of TLC finds itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n < 19 /\ n' = n + 1 /\ k' = k /\ (n = 6 /\ k = 0 => 1 + "x" = 2)
Inv == n >= 0
Prop == [](n = 2 /\ k = 1 => [](n # 16))
====
