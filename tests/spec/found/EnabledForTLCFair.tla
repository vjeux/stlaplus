---- MODULE EnabledForTLCFair ----
\* The same for fairness: Next changes v, but not the number that stands at WF. A broken property was not found.
EXTENDS Integers, Sequences
VARIABLES v, w
J == INSTANCE EnabledForTLCInst WITH v <- w, w <- v
Init == v = 5 /\ w = 2
Next == \/ w' = (w + 1) % 3 /\ v' = v
        \/ UNCHANGED <<v, w>>
Spec == Init /\ [][Next]_<<v, w>>
Fair == J!Fair
====
