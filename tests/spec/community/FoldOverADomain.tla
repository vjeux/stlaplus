---- MODULE FoldOverADomain ----
\* As FoldInAConstraint: the set is the domain of a function, and FoldFunction goes through that.
EXTENDS Integers, FiniteSets, Functions
VARIABLES n, s
Init == n = 0 /\ s = {}
Next == n < 3000 /\ \E r \in 0..1 : n' = n + 1 /\ s' = IF n % 4 = 3 THEN {} ELSE s \cup [a : {n % 3, 1}, b : {r, 1}]
Con == FoldFunction(LAMBDA m, c : c + m, 0, [x \in s |-> 1]) % 3 # 1 \/ n % 5 = 0
====
