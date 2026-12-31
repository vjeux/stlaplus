---- MODULE NamesInALambda ----
\* The names of a LET in a LAMBDA, whose body can be a LET itself, in one with an operator as an argument, and in a definition with a prime: each has to have its value in the right state.
EXTENDS Integers, Sequences
VARIABLES n, m
Two(F(_), a) == F(F(a))
Refs(w, r) == Two(LAMBDA i : LET o == w IN IF o = 1 THEN i ELSE LET data == r keys == {k \in 1..3 : k > data} IN IF i \in keys THEN i + 1 ELSE i, r)
Later(x) == Two(LAMBDA i : LET a == x b == a + i IN IF b > 3 THEN b - LET c == a IN c ELSE b, x)
With(G(_), x) == LET H(y) == LET z == G(y) IN z + z IN Two(LAMBDA i : LET q == H(i) IN q + x, x)
Primed(x) == LET p == x IN Two(LAMBDA i : LET s == p' t == p IN i + s - t, p)
Init == n = 0 /\ m = 0
Next == n < 5 /\ n' = n + 1 /\ m' = Refs(n, m % 4) + Later(n) + Later(n)' + With(LAMBDA v : LET w == v % 3 IN w, n) + Primed(n)
====
