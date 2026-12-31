---- MODULE ManyValuesInLittleMemory ----
\* many states
\* not through the disk
\* Many states and many values: a bag of messages that only grows, as in models of protocols. The arrays for the values get larger again and again, and nobody needs the ones before any more. After a collection that leaves out what is old they still count as alive, and then the store ended too early: see `Untimely.java`,
\* which gives it 64 to 256 MB.
EXTENDS Naturals, TLC
CONSTANTS Kinds, Nodes, Most
VARIABLES bag, at
Message == [kind: Kinds, from: Nodes, to: Nodes]
Send(b, m) == IF m \in DOMAIN b THEN [b EXCEPT ![m] = @ + 1] ELSE b @@ (m :> 1)
Init == bag = <<>> /\ at = [n \in Nodes |-> 0]
Step(n, m) == /\ at[n] < Most
              /\ m.from = n
              /\ bag' = Send(bag, m)
              /\ at' = [at EXCEPT ![n] = @ + 1]
Next == \E n \in Nodes : \E m \in Message : Step(n, m)
Small == \A m \in DOMAIN bag : bag[m] <= Most
====
