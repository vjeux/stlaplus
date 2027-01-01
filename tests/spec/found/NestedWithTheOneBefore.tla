---- MODULE NestedWithTheOneBefore ----
EXTENDS Integers
\* The same with the set before the last one. It ended with 'out of memory' after 400 states, and TLC finds 1,001.
VARIABLES msgs, old, n
Init == n = 0 /\ msgs = [a : {1, 2}] /\ old = msgs
Next == n < 1000 /\ n' = n + 1 /\ old' = msgs /\ msgs' = msgs \cup old
====
