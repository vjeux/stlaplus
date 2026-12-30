---- MODULE OnlyMembersAndALookInside ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* TLC's evaluator is asked about E by its members. First E is a list, where nothing is found in an empty set, and then a filter without members, where TLC compares <<{}, 1>> with S \X S and fails. So the two are different questions, and nobody who only knows the members may look for something in the filter.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
AllP == {<<i, j>> : i \in S, j \in S}
Top(E, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE <<<<{}, 1>> \in E, Sum(E, 1)>>
Init == x \in {0, 4, 8, 12, 16, 20} /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ UNCHANGED <<x, y>> /\ o' = <<Top({p \in {q \in AllP : y < 9} : p[1] < x % 4}, 1), Top({p \in S \X S : p[1] < x % 4}, 1)>>
====
