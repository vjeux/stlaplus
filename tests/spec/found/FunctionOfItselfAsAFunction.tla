---- MODULE FunctionOfItselfAsAFunction ----
\* The body makes a function of the values of the function itself, for the members of a set and for something smaller, or the value is such a function.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
G(S) == LET g[x \in SUBSET S] == IF x = {} THEN 0 ELSE LET f == [y \in x |-> g[x \ {y}]] z == CHOOSE y \in x : TRUE IN f[z] + Cardinality({f[y] : y \in x}) IN g[S]
H(S) == LET g[x \in SUBSET S] == IF x = {} THEN <<>> ELSE [y \in x |-> g[x \ {y}]] IN g[S]
Init == n = 0 /\ s = {1, 2} /\ a = 0
Next == n < 9 /\ n' = n + 1 /\ s' = (IF n % 4 = 3 THEN {n % 5} ELSE s \cup {n % 4}) /\ a' = G(s) + Cardinality(DOMAIN H(s))
Inv == s = {} \/ \A y \in s : H(s)[y] = H(s \ {y})
====
