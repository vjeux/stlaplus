---- MODULE EarlyInTheLastOneWithoutAValue ----
\* Z fails at its end, and it is the last one: so C has no value when Z asks for D, and no definition gets one after that. C fails itself whenever somebody works it out for its value, because of its second part, but D only asks for the first.
EXTENDS Integers, Sequences, FiniteSets, TLC
RECURSIVE Z
First == [a |-> 0, z |-> 0]
C(x) == [z |-> x, a |-> 2]
D(k) == ToString(C(k)) \o ToString({i \in 1..5 : i # k})
Z == <<{D(j) : i \in 1..900, j \in 1..2}, 1 \div 0>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<{D(j) : i \in 1..9, j \in 1..2}>>
        /\ PrintT(out')
====
