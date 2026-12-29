---- MODULE PrintsOnceInARange ----
\* A field that is looked for in a..b: whoever makes the record prints, and TLC asks for it once.
EXTENDS Integers, TLC
VARIABLE n
F(x) == IF PrintT(<<"asked", x>>) THEN [a |-> x % 3, b |-> 0] ELSE [a |-> 0, b |-> 0]
In(x) == F(x).a \in 0..2
Out(x) == F(x + 10).a \notin 3..x + 3
Same(x) == F(x + 20).a = 1
Init == n = 0
Next == n < 5 /\ n' = n + 1
Inv == In(n) /\ Out(n) /\ (Same(n) \/ TRUE)
====
