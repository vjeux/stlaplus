---- MODULE FunctionThatHasItsNamesInEnabled ----
\* g is kept as it was written, with the names of the place where it was made. In ENABLED somebody applies it, and TLC works out what a and b stand for once more there: each time that this prints, it can be seen.
EXTENDS Integers, TLC
VARIABLES x, up
Say(n, v) == IF PrintT(<<n, v>>) THEN v ELSE 0
Make(a) == LET b == Say("b", a + 1) IN [i \in Nat |-> i + a + b]
Quiet(a) == LET b == a + 1 IN [i \in Nat |-> i + a + b]
Init == x = 0 /\ up = 0
Next == x < 3 /\ x' = x + 1 /\ (LET g == Make(Say("a", x))  h == Quiet(x) IN /\ g[1] > 0 /\ h[1] > 0
        /\ ENABLED (x' = g[2] + h[2])
        /\ up' = g[1] + h[1])
====
