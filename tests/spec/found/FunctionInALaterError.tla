---- MODULE FunctionInALaterError ----
\* options: -continue
\* The property fails in each step up to the fifth one, and TLC goes on. The second time it has to name the function as it was written, too, not with the list of its values: the compiler may only have a function in another form than TLC if each error is evaluated again on TLC's states.
EXTENDS Integers
VARIABLES n, v
F == <<[s \in {x \in SUBSET {1, 2} : x # {}} |-> 1]>>
Init == n = 0 /\ v = [s \in {x \in SUBSET {1, 2} : x # {}} |-> 1]
Next == n < 10 /\ n' = n + 1 /\ v' = F[1]
Prop == [][(n < 5 => (TRUE /\ v)) \/ TRUE]_<<n, v>>
====
