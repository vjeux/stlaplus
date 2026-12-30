---- MODULE OnlyMembersAndEnabled ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* ENABLED looks for a next state of its own, and works E out again for that one: its value outside of ENABLED doesn't count there.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Sum(E, n) == Cardinality(UNION {[1..j -> E] : j \in 0..n})
Top(E, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE <<Sum(E, 1), ENABLED (x' = 1 /\ y' = 0 /\ o' = o /\ Sum(E, 1) > 3)>>
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ x' = (x + 1) % 21 /\ y' = y /\ o' = Top({p \in S \X S : p[1] < x'}, 1)
====
