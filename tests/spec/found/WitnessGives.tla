---- MODULE WitnessGives ----
\* Under \E in an initial predicate, x = e gives x its value. An action would only test it there, because x has no prime.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Init == y \in 0..2 /\ (\E e \in {1, 2, 3} : x = e /\ z = e * y)
Next == FALSE /\ UNCHANGED <<x, y, z>>
====
