---- MODULE FunctionOfItselfWhereItWasMade ----
\* The function that uses itself reads a variable and a name of the place where it was made, and somebody else applies it, in the next state and with other values of the same names.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, FiniteSets, Sequences
VARIABLES n, s, a
Ap(f, n1, S) == f[S] + n1
Made(S, k) == LET g[x \in SUBSET S] == IF x = {} THEN n ELSE LET y == CHOOSE y \in x : TRUE IN k + y + g[x \ {y}] IN g
Use(S, k) == Ap(Made(S, k + 1), k, S \ {k})
Init == n = 0 /\ s = {1, 2} /\ a = 0
Next == n < 9 /\ n' = n + 1 /\ s' = (IF n % 4 = 3 THEN {n % 5} ELSE s \cup {n % 6}) /\ a' = Use(s, 1) + Use(s, 2)
Inv == Use(s, 0) + Made(s, 3)[s] >= n
====
