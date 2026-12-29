---- MODULE SetsAsWritten ----
\* [S -> T], [a : S, b : T] and S \X T: in which order their parts are worked out, and what can be seen of them later.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
F(k) == [P("D", {2, 1}) -> P("R", {k, 7})]
A(k) == <<Cardinality(F(k)), F(k), [i \in 1..2 |-> 7] \in F(k), CHOOSE f \in F(k) : f[2] = 7>>
R(k) == [b : P("b", {k}), a : P("a", {3, 2, k})]
B(k) == <<R(k), Cardinality(R(k)), CHOOSE r \in R(k) : r.a = 2, [a |-> 2, b |-> k] \in R(k), ToString(R(k))>>
X(k) == P("1", {k, 3}) \X P("2", {2, 1})
C(k) == <<X(k), Cardinality(X(k)), <<3, 1>> \in X(k), {p[1] : p \in X(k)}, ToString(X(k)), ToString(F(k))>>
G(k) == LET r == R(k) IN <<\A s \in r : s.a > 0, r, r = R(k), ToString(r)>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(x), G(x)>>
====
