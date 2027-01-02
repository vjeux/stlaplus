---- MODULE ViewAliasShowsTheNextState ----
EXTENDS Integers, TLC
\* With a VIEW, TLC hasn't sorted the last state when it prints the trace, and an ALIAS can show it by a prime. A state that comes out of our store is sorted (Exact.SHOWN).
Names == [a |-> 0, b |-> 0]
VARIABLES n, v
Init == n = 0 /\ v = ([b |-> 0, a |-> 1] :> 7)
Next == n < 500 /\ n' = n + 1 /\ v' = ([b |-> n, a |-> 1] :> 7)
Look == n
Inv == n # 450
Al == [n |-> n, x |-> v']
====
