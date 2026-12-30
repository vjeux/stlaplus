---- MODULE PropertyLateAfterUnfinished ----
\* Four ways side by side. On one of them the next state has no value for k, and on another one a temporal property is violated some ten steps later, which a worker of TLC finds itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n < 19 /\ n' = n + 1 /\ (IF n = 6 /\ k = 0 THEN TRUE ELSE k' = k)
Inv == n >= 0
Prop == [](n = 2 /\ k = 1 => [](n # 16))
====
