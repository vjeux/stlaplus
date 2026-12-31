---- MODULE LinkedWithNoBoolean3 ----
\* One of the parts is neither TRUE nor FALSE: the text names the expression, and what it is.
EXTENDS Integers
VARIABLES n, out
D(x) == x = 1 => <<x>>
Init == n = 0 /\ out = 0
Next == n < 4 /\ n' = n + 1 /\ out' = IF n < 2 THEN n ELSE D(IF n = 2 THEN 3 - n ELSE n)
====
