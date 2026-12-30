---- MODULE OnlyMembersInAnAnswer ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* The answer is the filter itself. With only its members it would be one that TLC has listed, and then nobody would find out that TLC can't compare <<{}, 1>> with S \X S. Such an answer is only possible if a state has a filter, too: w.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o, w
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
Give(E, n) == IF {i \in {n} : i > 90} # {} THEN {} ELSE IF Sum(E, n) > 90 THEN {} ELSE E
Init == x \in {0, 4, 8, 12, 16, 20} /\ y \in 0..3 /\ o = <<>> /\ w = {p \in S \X S : p[1] < y}
Next == o = <<>> /\ UNCHANGED <<x, y, w>> /\ o' = <<(<<{}, 1>> \in Give({p \in S \X S : p[1] < x % 4}, 1))>>
====
