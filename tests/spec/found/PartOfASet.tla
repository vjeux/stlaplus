---- MODULE PartOfASet ----
\* S \subseteq T with sets that print: S comes first.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
S(k) == P("S", {1, k})
T(k) == P("T", 0..k)
A(k) == S(k) \subseteq T(k)
B(k) == IF {<<1, k>>} \subseteq ({1} \X {k, 2}) THEN 1 ELSE 2
C(k) == {i \in Nat \cup {} : FALSE} \subseteq {}
D(k) == (SUBSET {1, k}) \subseteq SUBSET T(k)
E(k) == {} \subseteq {k} /\ ({} \subseteq P("n", {k}))
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), D(x), E(x)>>
====
