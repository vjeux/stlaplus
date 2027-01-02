---- MODULE ArgumentTwiceUnderAPrime ----
EXTENDS Integers, TLC
\* Under a prime there is no next state, and TLC works an argument out again for each one who asks. So nobody sees that `=` has sorted the record: the second text is as it was written (LazyValue.keeps). Inv is violated in TLC.
Names == [a |-> 0, b |-> 0]
VARIABLES n, out
V(k) == [b |-> k, a |-> 1]
F(p) == <<ToString(p), p = V(4), ToString(p)>>
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = (F(V(n % 7)))'
Inv == n < 450 \/ out[1] # out[3]
====
