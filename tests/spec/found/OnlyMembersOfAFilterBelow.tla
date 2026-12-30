---- MODULE OnlyMembersOfAFilterBelow ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* The set below is a filter itself, and both conditions count.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
Top(E, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE <<Sum(E, 1), n>>
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ UNCHANGED <<x, y>> /\ o' = <<Top({q \in {p \in S \X S : p[1] < x % 4} : q[2] < y}, 1)>>
====
