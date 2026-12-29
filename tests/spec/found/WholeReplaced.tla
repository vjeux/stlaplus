---- MODULE WholeReplaced ----
\* The same for definitions that stand in the place of constants, and one that uses such a constant.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
CONSTANTS K, L
OpK == {i \in 1..3 : PrintT(<<"k", i>>)}
OpL == \A i \in 1..2 : TLCEval(Print("l", TRUE))
Use(k) == IF k > 9 THEN {} ELSE K \cup {k}
One == {i + 1 : i \in Use(5)}
ASSUME \A i \in K : PrintT(<<"as", i, L>>)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<K, L, One, Use(x)>>
====
