---- MODULE OnlyMembersForTwoNames ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* Two names stand for two filters over the same set, and the question is about both.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
Fst(E, F) == IF {i \in {1} : i > 90} # {} THEN 0 ELSE <<Sum(E, 1), Sum(F, 1)>>
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ UNCHANGED <<x, y>> /\ o' = <<Fst({p \in S \X S : p[1] < x % 4}, {p \in S \X S : p[2] < y})>>
====
