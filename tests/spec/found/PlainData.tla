---- MODULE PlainData ----
\* Tuples, sets and records with nothing in them but numbers, strings, TRUE and FALSE. SANY makes one node for each of them, and the parts only when somebody asks: the compiler asks for all of these.
EXTENDS Naturals, Sequences, FiniteSets
VARIABLES i, x, seen
Table == <<[k |-> 3, l |-> <<"c", TRUE>>, m |-> {3, 1, 2}], [m |-> {2, 1, 3}, k |-> 1, l |-> <<"a", FALSE>>], [l |-> <<"b", TRUE>>, m |-> {}, k |-> 2]>>
At(n) == <<[k |-> 3, l |-> <<"c", TRUE>>, m |-> {1, 2, 3}], [k |-> 1, l |-> <<"a", FALSE>>, m |-> {1, 2, 3}], [k |-> 2, l |-> <<"b", TRUE>>, m |-> {}]>>[n]
Init == i = 1 /\ x = [k |-> 0, l |-> <<"z", TRUE>>, m |-> {9, 7, 8}] /\ seen = {}
Next == \/ i < 3 /\ i' = i + 1 /\ x' = Table[i'] /\ seen' = seen \cup {x.k}
        \/ x \in {[k |-> 1, l |-> <<"a", FALSE>>, m |-> {3, 2, 1}], [k |-> 2, l |-> <<"b", TRUE>>, m |-> {}]} /\ x' = [x EXCEPT !.l = <<"d", FALSE>>] /\ UNCHANGED <<i, seen>>
        \/ x.l = <<"d", FALSE>> /\ x' = At(i) /\ i' \in {1, 2, 3} /\ seen' = seen \ {0, 5, 6}
        \/ i = 3 /\ i' = 1 /\ x' = [m |-> {7, 8, 9}, l |-> <<"z", TRUE>>, k |-> 0] /\ seen' = {}
Inv == i > 3 \/ Table[i] = At(i)
Inv2 == Cardinality(seen) < 3
====
