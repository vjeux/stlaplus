---- MODULE ConstOrder ----
\* While the constants get their values, one of them uses a definition, then the name in it gets its value, then another one uses the same definition. So the value is there for the second one, and nothing is worked out again.
EXTENDS Integers, TLC
CONSTANTS K, L, M
VARIABLES v, out
Base == Print("base", 3)
Helper(a) == IF a > 100 THEN 0 ELSE a + Base
OpK == Helper(1)
After1 == Helper(2)
After2 == Helper(3) + Helper(4)
WithL(a) == IF a > 100 THEN 0 ELSE a + L
OpL == Print("L", 5)
OpM == WithL(1)
UseM(a) == IF a > 100 THEN 0 ELSE WithL(a) + M
After3 == UseM(1) + UseM(2)
Init == v = 0 /\ out = <<>>
Next == v < 3 /\ v' = v + 1 /\ out' = <<K, M, After1, After2, After3, Helper(v)>>
====
