---- MODULE NestedMessages ----
EXTENDS Integers
\* Messages as people write them: a set of records for each step. The code needed twenty times as long as TLC for such sets.
VARIABLES sent, msgs, k
Init == sent = {} /\ msgs = {} /\ k = 0
Send == \E p \in 1..2, t \in 1..3 : <<p, t>> \notin sent /\ sent' = sent \cup {<<p, t>>} /\ msgs' = msgs \cup [type : {t}, from : {p}, to : 1..3] /\ k' = 0
Work == k < 5 /\ k' = k + 1 /\ UNCHANGED <<sent, msgs>>
Next == Send \/ Work
Inv == \A m \in msgs : <<m.from, m.type>> \in sent
====
