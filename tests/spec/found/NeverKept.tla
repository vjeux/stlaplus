---- MODULE NeverKept ----
\* IsFiniteSet and IsInjective only get functions here that TLC has listed, although others are kept as they were written in the same specification. So the code can do the rest, and it has to stay right that this one fails and that one does not.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, s, v, f
Inj(g) == IsFiniteSet(g) /\ \A i, j \in DOMAIN g : g[i] = g[j] => i = j
Init == n = 0 /\ s = {1, 2} /\ v = <<>> /\ f = [x \in SUBSET {1} |-> 0]
Next == n < 9 /\ n' = n + 1 /\ s' = (IF n % 4 = 3 THEN {n % 5} ELSE s \cup {n % 6}) /\ v' = (CHOOSE g \in [1..Cardinality(s) -> s] : Inj(g)) /\ f' = [x \in SUBSET {n % 3} |-> Cardinality(x) + f[{}]]
Inv == Len(v) < 7 /\ f[{}] >= 0 /\ Cardinality(DOMAIN f) = 2
====
