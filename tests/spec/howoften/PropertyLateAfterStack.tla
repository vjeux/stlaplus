---- MODULE PropertyLateAfterStack ----
\* Four ways side by side. On one of them the next-state relation comes to an operator without an end, and on another one a temporal property is violated some ten steps later, which a worker of TLC finds itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k
RECURSIVE F(_)
F(i) == 1 + F(i + 1)
Init == n = 0 /\ k \in 0..3
Next == n < 19 /\ n' = n + 1 /\ k' = k /\ (n = 6 /\ k = 0 => F(1) = 2)
Inv == n >= 0
Prop == [](n = 2 /\ k = 1 => [](n # 16))
====
