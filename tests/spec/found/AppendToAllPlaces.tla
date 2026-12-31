---- MODULE AppendToAllPlaces ----
(* A sequence has at most sixteen places in registers. With all of them, Append was a question to TLC's evaluator each time, also for a short one. Now the code does it, and only one that is full is a question. Here q gets longer than sixteen, too. *)
EXTENDS Integers, Sequences
VARIABLES q, n
\* form of q: sequence of 4 x 0..2
Init == q = <<>> /\ n = 0
Next == /\ n < 26 /\ n' = n + 1
        /\ \/ q' = Append(q, n % 3)
           \/ Len(q) > 12 /\ q' = Tail(Tail(q))
           \/ n % 7 = 5 /\ Len(q) > 3 /\ q' = Append(Tail(q), 2)
Fine == Len(q) <= n /\ \A i \in 1..Len(q) : q[i] \in 0..2
====
