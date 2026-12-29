---- MODULE SpreadFailsFirst ----
\* The same the other way round: the record without the field comes first, and TLC fails there, although one behind it would decide.
\* compiler: -Dstla.compile.spread=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, msgs, a
Init == n = 0 /\ msgs = {} /\ a = 0
Send == n < 6 /\ n' = n + 1 /\ msgs' = msgs \cup {IF n = 2 THEN [id |-> n + 1, kind |-> "last"] ELSE [id |-> n + 1, kind |-> "one", to |-> n % 3]} /\ UNCHANGED a
Look == n = 6 /\ n' = 7 /\ msgs' = {m \in msgs : m.id # 3 \/ a = 0} /\ a' = Cardinality({m \in msgs : m.id > 3 /\ m.to = 0})
Fail == n = 7 /\ n' = 8 /\ msgs' = msgs /\ a' = (CHOOSE m \in msgs : m.to = 1).id
Next == Send \/ Look \/ Fail
====
