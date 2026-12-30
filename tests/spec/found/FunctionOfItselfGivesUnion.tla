---- MODULE FunctionOfItselfGivesUnion ----
\* The value is a list of no members at the end and else the UNION of a function that is made in between. TLC lists that at once, so the code gets a number for the list. One set in it can be one that TLC keeps as it was written, and then it is TLC that has to do it.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, s, a, b
Perms(S) == LET g[x \in SUBSET S] == IF x = {} THEN {<<>>} ELSE LET p == [y \in x |-> {Append(q, y) : q \in g[x \ {y}]}] IN UNION {p[y] : y \in x} IN g[S]
Subs(S) == LET g[x \in SUBSET S] == IF x = {} THEN {{}} ELSE LET y == CHOOSE y \in x : TRUE IN UNION {g[x \ {y}], SUBSET {y}, {{y, 9}}} IN g[S]
Init == n = 0 /\ s = {1, 2} /\ a = 0 /\ b = {}
Next == n < 9 /\ n' = n + 1 /\ s' = (IF n % 4 = 3 THEN {n % 5} ELSE s \cup {n % 4}) /\ a' = Cardinality(Perms(s)) /\ b' = Subs(s) \cup {{Len(p)} : p \in {q \in Perms(s) : Len(q) < 2 \/ q[1] < q[2]}}
Inv == \A p \in Perms(s) : Cardinality({p[i] : i \in 1..Len(p)}) = Cardinality(s)
====
