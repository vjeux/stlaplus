---- MODULE SharedListAlways ----
\* As SharedList, in a property.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, b
Init == a = 0 /\ b = 0
Next == (b = 0 /\ b' = 1 /\ a' = 2) \/ (b = 1 /\ b' = 0 /\ a' = a)
Prop == [](LET s == {x \in SUBSET {1, 2} : Cardinality(x) > 7} IN (b = 1 => Cardinality(s) >= 0) /\ (a = 2 => {5} \cap s = {}))
====
