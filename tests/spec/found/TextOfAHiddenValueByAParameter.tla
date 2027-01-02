---- MODULE TextOfAHiddenValueByAParameter ----
\* The VIEW hides f, so TLC never sorts the record that stands in the domain of f, and its text has the fields as they were written. Inside of F the value is only a parameter, which is a constant for SANY. Nobody may take that for a value that is no state.
EXTENDS Naturals, TLC
VARIABLES x, f, bad
F(v) == ToString(v)
Init == x = 0 /\ f = ([a |-> 1, b |-> 0] :> 7) /\ bad = FALSE
Next == /\ x' = IF x < 450 THEN x + 1 ELSE 0
        /\ f' = ([b |-> x, a |-> 1] :> 7)
        /\ bad' = (bad \/ (x = 420 /\ F(f) # ToString([a |-> 1, b |-> 419] :> 7)))
View == <<x, bad>>
Inv == ~bad
====
