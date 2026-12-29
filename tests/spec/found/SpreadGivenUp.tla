---- MODULE SpreadGivenUp ----
\* The first copies of a condition are written, and then it gets too long: what comes in their place has to begin again with the first record, and all that they had done is gone.
\* compiler: -Dstla.compile.spread=60 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, msgs, last, a, b
Init == n = 0 /\ msgs = {} /\ last = [id |-> 0, from |-> 0, to |-> 1] /\ a = 0 /\ b = 0
Send == n < 4 /\ n' = n + 1 /\ \E x \in 0..4, y \in 0..2 : (x + 2 * y) % 5 = n % 5 /\ last' = [id |-> n, from |-> x, to |-> y] /\ msgs' = msgs \cup {last'} /\ UNCHANGED <<a, b>>
Look == n = 4 /\ n' = 5 /\ msgs' = msgs /\ last' = (CHOOSE m \in msgs : m.from = last.to \/ (m.to > last.to /\ m.id < last.id) \/ m = last)
        /\ a' = (IF \A m \in msgs : m.from # last.to \/ m.id < last.id THEN 1 ELSE 2) /\ b' = (IF \E m \in msgs, k \in msgs : m.from = k.to /\ m.id < k.id /\ k.from # last.from THEN 1 ELSE 2)
Next == Send \/ Look
====
