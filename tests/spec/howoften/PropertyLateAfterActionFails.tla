---- MODULE PropertyLateAfterActionFails ----
\* Four ways side by side. On one of them Act can't be evaluated, and on another one a temporal property is violated some ten steps later, which a worker of TLC finds itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n < 19 /\ n' = n + 1 /\ k' = k
Inv == n >= 0
Act == [][n = 5 /\ k = 0 => 1 + "x" = 2]_<<n, k>>
Prop == [](n = 2 /\ k = 1 => [](n # 16))
====
