---- MODULE SpreadTakesTheFirst ----
\* Many records fit, and TLC takes the first one that is there, in its own order, also if that is the very first one that there can be. What fits depends on the state, so the loop goes over all of them.
\* compiler: -Dstla.compile.spread=0 -Dstla.compile.first=0
EXTENDS Integers, FiniteSets
VARIABLES n, msgs, a, b
Init == n = 0 /\ msgs = {} /\ a = 0 /\ b = 0
Send == n < 6 /\ n' = n + 1 /\ msgs' = msgs \cup {[id |-> (n * 5 + 3) % 6, to |-> (n + 1) % 2]} /\ UNCHANGED <<a, b>>
Take == msgs # {} /\ n' = n + 1 /\ n < 9 /\ LET m == CHOOSE x \in msgs : x.to + n < 20 \/ x.id = n IN /\ msgs' = msgs \ {m} /\ a' = m.id /\ b' = (CHOOSE x \in msgs : x.to = m.to \/ x.id + b > 9).id
Next == Send \/ Take
====
