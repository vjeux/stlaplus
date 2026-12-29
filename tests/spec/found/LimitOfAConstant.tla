---- MODULE LimitOfAConstant ----
\* TLC works out K before the search, and swallows the error. It comes where somebody uses K.
\* options: -maxSetSize 20000
EXTENDS Integers
VARIABLES n, a
K == {x \in 0..20000 : x % 7 # 9}
Init == n = 0 /\ a = 0
Next == n < 500 /\ n' = n + 1 /\ a' = IF n < 499 THEN 0 ELSE IF n \in K THEN 1 ELSE 2
====
