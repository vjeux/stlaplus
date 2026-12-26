---- MODULE KeptTwice ----
(* The same expression in an invariant and in an action, with a function that TLC has kept as it was written. In the invariant nobody can see that. But in the action the function goes into the state, and the error at the end
   tells which kind of function it is. *)
EXTENDS Integers
VARIABLES n, a, f
In(h) == [y |-> h].y
D(b) == LET h == [i \in 1..2 |-> i] IN IF b /\ h[1] = 1 THEN In(h) ELSE <<>>
Init == n = 0 /\ a = 0 /\ f = <<1, 2>>
Next == n < 60 /\ n' = n + 1 /\ a' \in 0..2 /\ f' = D(n # 7) /\ (n = 50 => IF f THEN TRUE ELSE FALSE)
Inv == D(n # 8) = <<1, 2>> \/ n = 8
====
