---- MODULE PropertyAfterADeadlock ----
\* The deadlock is at x = 3. The others are on their way to x = 13, and from there back to 2, which violates Prop. The graph has the way there only by then.
\* workers: 2 4 8
EXTENDS Integers, TLC
VARIABLES x, s
Go(y) == x' = y /\ s' = 1..2
Init == x = -60 /\ s = 1..2
Next ==
  \/ x < 0 /\ Go(x + 1)
  \/ x = 0 /\ (Go(1) \/ Go(10))
  \/ x = 1 /\ Go(2)
  \/ x = 2 /\ Go(3)
  \/ x \in 10..12 /\ Go(x + 1)
  \/ x = 13 /\ Go(10)
  \/ x = 13 /\ Go(14)
  \/ x = 13 /\ x' = 1 /\ s' = {n \in 0..3 : n \in {1, 2}}
Prop == [](x = 13 => [](x = 10 => [](x = 13 => [](x # 2))))
====
