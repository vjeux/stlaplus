---- MODULE PlainMany ----
\* The same for the values of a function, from an initial state on.
EXTENDS Naturals, Sequences, FiniteSets, TLC
VARIABLES x, y
Init == x \in {{}, 1..2} /\ y = [i \in 1..3 |-> {}]
Next == \E i \in 1..3 : /\ \/ y' = [y EXCEPT ![i] = {}] \/ y' = [y EXCEPT ![i] = 1..0] \/ y' = [y EXCEPT ![i] = {1}] \/ y' = [y EXCEPT ![i] = 1..1] \/ y' = [y EXCEPT ![i] = {2, 1}] \/ y' = [y EXCEPT ![i] = 1..2] \/ y' = [y EXCEPT ![i] = @ \cup x]
        /\ x' = IF i = 1 THEN y[2] ELSE x
Small == Cardinality({i \in 1..3 : y[i] = {}}) > 0
Odd == ~(y[3] = {1} /\ x = {1, 2} /\ y[1] = {2, 1})
====
