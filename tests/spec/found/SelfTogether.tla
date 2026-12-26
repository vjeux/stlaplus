---- MODULE SelfTogether ----
(* Two operators that use each other. What the analysis finds for Odd while it looks at Even follows from an answer for Even that is not complete yet. So it must not be remembered for the next call with the same argument. *)
EXTENDS Integers
VARIABLES n, seen, size
\* form of size: 0..255
RECURSIVE Even(_), Odd(_)
Even(s) == IF s = {} THEN 0 ELSE LET x == CHOOSE x \in s : TRUE IN Odd(s \ {x}) + 1
Odd(s) == IF s = {} THEN 0 ELSE LET x == CHOOSE x \in s : TRUE IN Even(s \ {x}) + 1
Init == n = 0 /\ seen = {} /\ size = 0
Next == n < 12 /\ n' = n + 1 /\ (\E k \in 1..8 : seen' = seen \cup {k}) /\ size' = (IF n < 6 THEN 0 ELSE Even(seen))
====
