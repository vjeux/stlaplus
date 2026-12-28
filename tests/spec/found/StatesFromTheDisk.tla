---- MODULE StatesFromTheDisk ----
\* More states wait than the queue has room for, so they go to the disk. What comes back has names and strings of its own, which are equal to the others, but are not the same objects.
\* many states
EXTENDS Integers
VARIABLE r
Kind(m) == m.kind
IsAsk(m) == m.kind = "ask"
Body(m) == m.body
Init == \E i \in 1..30000 : r = [id |-> i, kind |-> "ask", body |-> [num |-> i % 7, who |-> IF i % 2 = 0 THEN "a" ELSE "b"]]
Next == IsAsk(r) /\ Body(r).who = "a" /\ r' = [r EXCEPT !.kind = "tell"]
Inv == (Kind(r) = "tell" => Body(r).who = "a") /\ Body(r).num < 7
====
