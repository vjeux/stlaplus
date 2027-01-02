---- MODULE AnswerOutsideAndUnderAPrime ----
EXTENDS Integers, TLC
\* The same call with the same number outside of a prime and under one. TLC keeps the argument of G outside and works it out again under the prime, so the two have different values, and an answer of the one is none for the other (Answers.way).
Names == [a |-> 0, b |-> 0]
VARIABLES n, out
V(k) == [b |-> k, a |-> 1]
G(p) == <<p = V(4), ToString(p)>>
F(k) == IF k > 99 THEN <<1, 2, 3, 4, 5, 6>> ELSE IF k + 1 > 98 THEN <<2, 3, 4, 5>> ELSE G(V(k))
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = IF n % 2 = 0 THEN F(n % 3) ELSE (F(n % 3))'
====
