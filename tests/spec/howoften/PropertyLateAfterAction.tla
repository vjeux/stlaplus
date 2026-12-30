---- MODULE PropertyLateAfterAction ----
\* Four ways side by side. On one of them Act, a property of steps, is violated, and on another one a temporal property is violated some ten steps later, which a worker of TLC finds itself.
EXTENDS Integers, Sequences, TLC
VARIABLES n, k
Init == n = 0 /\ k \in 0..3
Next == n < 19 /\ n' = n + 1 /\ k' = k
Inv == n >= 0
Act == [][~(n = 5 /\ k = 0 /\ n' = 6)]_<<n, k>>
Prop == [](n = 2 /\ k = 1 => [](n # 16))
====
