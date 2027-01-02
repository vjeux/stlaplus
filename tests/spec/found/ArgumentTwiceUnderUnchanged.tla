---- MODULE ArgumentTwiceUnderUnchanged ----
EXTENDS Integers, TLC
\* UNCHANGED e works e out for the next state, where there is none behind it, and so do [A]_v and a property with a prime. The ways in which an argument goes along: through two definitions, in a record, to an operator that is handed on, into a loop, a function and a filter that TLC keeps.
Names == [a |-> 0, b |-> 0]
VARIABLES n, out
V(k) == [b |-> k, a |-> 1]
F(p) == <<ToString(p), p = V(4), ToString(p)>>
G(p) == <<F(p), ToString(p)>>
R(p) == <<ToString(p), p.x = V(4), ToString(p), p = [x |-> V(4)], ToString(p)>>
Ap(Op(_), x) == Op(x)
L(p) == <<\E z \in 1..3 : p = V(z), ToString(p), {ToString(p) : z \in 1..3}>>
Q(p) == LET f == [z \in 1..3 |-> ToString(p)] IN <<f[1], p = V(4), f[2], ToString(p)>>
W(p) == LET s == {z \in 1..3 : ToString(p) = "[a |-> 1, b |-> 3]"} IN <<2 \in s, p = V(4), 2 \in s, ToString(p)>>
All(k) == <<G(V(k)), R([x |-> V(k)]), Ap(LAMBDA p : F(p), V(k)), L(V(k)), Q(V(k)), W(V(k)), (LET p == V(k) IN F(p))>>
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = (All(n % 7))' /\ (UNCHANGED All(n % 7) \/ TRUE)
====
