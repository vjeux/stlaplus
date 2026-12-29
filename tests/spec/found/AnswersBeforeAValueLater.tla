---- MODULE AnswersBeforeAValueLater ----
\* The same with a print in between.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
CONSTANT C
U == UNION {{3, 0}, 1..2}
F(n) == IF \A i \in 0..n : \E j \in 0..n : j >= i THEN U = {0, 1, 2, 3} ELSE FALSE
Go(s) == {i \in s : PrintT(i)}
OpC == F(2)
Before == F(2)
Then == F(2) /\ Go(U) # {}
Last == F(2)
Asked(z) == IF z > 90 THEN <<>> ELSE <<C, Before, Then, Last, F(2)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
