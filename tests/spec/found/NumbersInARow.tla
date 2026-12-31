---- MODULE NumbersInARow ----
\* Several steps with numbers behind each other: which one fails, at the end of 32 bits, below 0 and with a remainder, and what is printed before that.
EXTENDS Integers, TLC
CONSTANT N
VARIABLES n, r
A(i) == ((i - 1) \div N + 1) * 2
B(i) == (((i - 1) % N) + 1) - 7
C(i) == (i * 1000 + 1) * 1000 - 5
D(i) == (((i + 1) * 2 - 3) % 5) \div 2 + 10
E(f, i) == f[((i - 1) % N) + 1]
P(i) == (Print(<<"asked", i>>, i) - 1) * 3 + 2
Init == n = -3 /\ r = <<>>
Next == n < 4000 /\ n' = (IF n < 9 THEN n + 1 ELSE n * 7 - 3) /\ r' = <<A(n), B(n), C(n), D(n), E(<<"a", "b", "c", "d">>, n), P(n), (n + 1) * 2 > 3, {x + 1 - 2 : x \in 1..3}>>
====
