---- MODULE TextOfAHiddenValueByAnOperatorOfALet ----
\* The VIEW hides f, so TLC never sorts the record that stands in the domain of f, and its text has the fields as they were written. Here it is the parameter of an operator that a LET defines.
EXTENDS Naturals, TLC
VARIABLES x, f, bad
Init == x = 0 /\ f = ([a |-> 1, b |-> 0] :> 7) /\ bad = FALSE
Next == /\ x' = IF x < 450 THEN x + 1 ELSE 0
        /\ f' = ([b |-> x, a |-> 1] :> 7)
        /\ bad' = (bad \/ (x = 420 /\ (LET L(v) == ToString(v) IN L(f)) # ToString([a |-> 1, b |-> 419] :> 7)))
View == <<x, bad>>
Inv == ~bad
====
