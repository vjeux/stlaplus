---- MODULE FunctionOfItselfOutside ----
\* A function that uses itself is code that calls itself, and it looks at each argument first. Here one of them is outside of the domain, but only three calls deep, only in the second name, and only in the last state. The whole ends with an error either way, so what counts is the first one. TLC looks for its place until its stack is full, and in one of six runs in Java it can't say any more what the error was then, see `Found.run`.
\* compiler: -Dstla.compile.first=0
\* workers: 2
\* whole error
EXTENDS Integers, FiniteSets
VARIABLES n, s, a
Sum(S, k) == LET g[x \in SUBSET S, i \in 0..3] == IF x = {} THEN i ELSE LET y == CHOOSE y \in x : TRUE IN y + g[x \ {y}, IF Cardinality(x) = 1 THEN i + k ELSE i] IN g[S, 1]
Init == n = 0 /\ s = {1, 2} /\ a = 0
Next == n < 9 /\ n' = n + 1 /\ s' = (IF n % 4 = 3 THEN {n % 5} ELSE s \cup {n % 6}) /\ a' = Sum(s, IF n < 7 THEN 1 + (n % 2) ELSE 3)
====
