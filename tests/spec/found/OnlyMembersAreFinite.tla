---- MODULE OnlyMembersAreFinite ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* Nothing is in this filter, but to find out if it is finite, TLC asks the set below, and that fails for Nat \cap Int.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
No == (SUBSET (Nat \cap Int)) \X {}
Top(E, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE <<IsFiniteSet(E), Sum(E, 1)>>
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ UNCHANGED <<x, y>> /\ o' = Top({f \in No : x > y}, 1)
====
