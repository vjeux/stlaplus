---- MODULE SpreadStopsInTime ----
\* The condition of a CHOOSE, of \E and of \A is a loop over all records that there can be. TLC stops at the first one that decides, and for one behind it the condition fails: a divisor is 0, or the record has no such field.
\* compiler: -Dstla.compile.spread=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, msgs, a, b, c
Init == n = 0 /\ msgs = {} /\ a = 0 /\ b = 0 /\ c = 0
Send == n < 12 /\ n' = n + 1 /\ msgs' = (IF Cardinality(msgs) > 4 THEN {} ELSE msgs) \cup {IF n % 4 = 3 THEN [id |-> n + 1, kind |-> "last"] ELSE [id |-> n + 1, kind |-> "one", to |-> n % 3]} /\ UNCHANGED <<a, b, c>>
Look == n < 12 /\ (\E m \in msgs : m.kind = "last") /\ n' = n + 1 /\ msgs' = msgs /\ a' = (CHOOSE m \in msgs : m.kind = "last" \/ 12 \div (m.id - n) # 99).id /\ b' = (IF \E m \in msgs : m.kind = "last" \/ m.to = n % 3 THEN 1 ELSE 2) /\ c' = (IF \A m \in msgs : m.kind = "one" /\ m.to # n % 3 THEN 1 ELSE 2)
Next == Send \/ Look
====
