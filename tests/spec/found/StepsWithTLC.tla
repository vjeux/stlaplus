---- MODULE StepsWithTLC ----
(* TLC has to do a part of nearly each state, there are 20 states to begin with, and each of them goes 20,000 steps. With several workers the store counted the level of each state that TLC got by going back to the first one, and took 24 s instead of 3. *)
\* workers: 4
\* many states
EXTENDS Integers, Sequences, TLC
VARIABLES t, x, q
Init == t = 0 /\ x \in 1..20 /\ q = <<>>
Next == t < 20000 /\ t' = t + 1 /\ x' = x /\ q' = SortSeq(<<t, (t * 7) % 1000, (t * 13) % 1009, x>>, <)
Inv == Len(ToString(q)) > 1
====
