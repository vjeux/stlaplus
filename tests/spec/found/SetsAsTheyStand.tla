---- MODULE SetsAsTheyStand ----
\* What comes out of the operators of sets, in the order that TLC has it in, before anybody sorts it.
EXTENDS Integers, TLC
VARIABLES n, out
A(x) == {3, x, 1, 2, 1}
B(x) == {2, 4, 3, x}
Both(S, T) == <<ToString(S \cap T), ToString(S \cup T), ToString(S \ T), ToString(UNION {S, T}), ToString(SUBSET S)>>
Is(S) == LET c == CHOOSE s \in S : s > 0 IN <<c, ToString(S)>>
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<Both(A(n), B(n)), Both(B(n), A(n)), Both(0..3, A(n)), Both(A(n), 0..3), Both({x \in A(n) : x > n}, B(n)), <<ToString(Nat \cap A(n)), ToString(A(n) \cap Nat), ToString(A(n) \ Nat)>>, Is(A(n)), Is(B(n))>>
====
