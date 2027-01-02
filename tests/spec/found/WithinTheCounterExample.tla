---- MODULE WithinTheCounterExample ----
\* After the error, TLC puts the trace in place of CounterExample for the postcondition. D comes to it, and has an answer from the search, where it's empty.
EXTENDS Integers, Sequences, FiniteSets, TLC, TLCExt
VARIABLES n, out
D(k) == IF k > 0 /\ k < 9 THEN <<k, Cardinality(CounterExample.state), {i \in 1..6 : i # k}>> ELSE <<>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = {<<D(j), D(j)>> : j \in 1..3, i \in 1..3}
Inv == n < 3
Post == PrintT({<<D(j), D(j)>> : j \in 1..3, i \in 1..3})
====
