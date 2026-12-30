---- MODULE ValueOfAFunctionThatIsAppliedFirst ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.values=2 -Dstla.compile.way=2
\* TLC applies g before it lists its values, keeps it as it was written, and then IsFiniteSet(g) fails. So nobody may work out the value of the name g before that.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, o
S == 0..2
Top(E, g, n) == IF {i \in {n} : i > 90} # {} THEN 0 ELSE <<<<E, n>>, <<g[1], IsFiniteSet(g)>>>>
Init == x \in 0..20 /\ y \in 0..3 /\ o = <<>>
Next == o = <<>> /\ UNCHANGED <<x, y>> /\ o' = <<Top({z \in S : z = y}, [i \in {1, 2} |-> IF i = 2 THEN "a" ELSE x], 1)>>
====
