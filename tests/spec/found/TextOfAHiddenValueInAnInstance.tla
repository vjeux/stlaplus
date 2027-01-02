---- MODULE TextOfAHiddenValueInAnInstance ----
\* The VIEW hides f, so TLC never sorts the record that stands in the domain of f, and its text has the fields as they were written. Here f stands for the constant of a module that is brought in with INSTANCE.
EXTENDS Naturals, TLC
VARIABLES x, f, bad
I == INSTANCE TextOfAHiddenValueInAnInstancea WITH c <- f
Init == x = 0 /\ f = ([a |-> 1, b |-> 0] :> 7) /\ bad = FALSE
Next == /\ x' = IF x < 450 THEN x + 1 ELSE 0
        /\ f' = ([b |-> x, a |-> 1] :> 7)
        /\ bad' = (bad \/ (x = 420 /\ I!Text # ToString([a |-> 1, b |-> 419] :> 7)))
View == <<x, bad>>
Inv == ~bad
====
