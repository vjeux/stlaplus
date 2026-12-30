---- MODULE OnlyMembersInTwoStates ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* E has another value in the next state, and one question asks about both.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
Fns(E, n) == UNION {[1..j -> E] : j \in 0..n}
Two(E, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE Cardinality(Fns(E, n) \cup Fns(E', n))
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ x' = (x + 1) % 21 /\ y' = (y + x) % 4 /\ o' = <<Two({p \in S \X S : p[1] < y}, 1)>>
====
