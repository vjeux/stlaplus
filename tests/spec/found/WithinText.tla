---- MODULE WithinText ----
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT K
RECURSIVE Row(_)
Row(S) == IF S = {} THEN "" ELSE LET x == CHOOSE x \in S : TRUE IN ToString(x) \o Row(S \ {x})
D(k) == IF k > 0 /\ k < 9 THEN <<k, ToString(K), ToString({<<x, k>> : x \in K})>> ELSE <<>>
====
