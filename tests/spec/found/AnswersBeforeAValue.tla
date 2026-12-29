---- MODULE AnswersBeforeAValue ----
\* A constant gets a value that TLC keeps as it was written. From then on a definition lists it, and an answer from before doesn't.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
CONSTANT C
U == UNION {{3, 0}, 1..2}
Before == {i \in U : PrintT(<<1, i>>)} # {}
F(n) == IF \A i \in 0..n : \E j \in 0..n : j >= i THEN U = {0, 1, 2, 3} ELSE FALSE
OpC == F(2)
Then == F(2)
After == {i \in U : PrintT(<<2, i>>)} # {}
Asked(z) == IF z > 90 THEN <<>> ELSE <<C, Before, F(2), Then, After, F(2)>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
