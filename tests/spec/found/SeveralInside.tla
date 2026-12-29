---- MODULE SeveralInside ----
\* Quantifiers over several names inside of each other, with names from outside, in a function, a filter and a LET.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
P(n, e) == Print(<<n, e>>, e)
A(i) == \A j \in {i}, k \in {j2 \in 1..3 : j2 > i} : LET z == P("z", j + k) IN \E l, m \in {z, i} : PrintT(<<i, j, k, l, m>>) /\ l # m
B(k) == [f \in 1..2 |-> {i + j + f : i, j \in {k, f}}]
C(k) == {<<i, j>> \in {k, 1} \X {f \in 0..2 : f # k} : \A l, m \in {i, j} : l + m < 4}
D(k) == \A i, j \in SUBSET {1, k} : (i \cup j) \subseteq {1, k} /\ Cardinality(i \cap j) < 3
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A(x), B(x), C(x), D(x)>>
====
