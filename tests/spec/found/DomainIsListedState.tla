---- MODULE DomainIsListedState ----
\* As DomainIsListed, for a function in a state: for the fingerprint TLC needs all of its values.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, o, f
Q == (({1, 2} \X {3}) \cup ({2, 0} \X {3}))
Three == {<<0, 3>>, <<1, 3>>, <<2, 3>>}
Init == n = 0 /\ o = 0 /\ f = [x \in Three |-> 0]
A == n < 60 /\ n % 10 # 9 /\ n # 25 /\ n' = n + 1 /\ o' = 0 /\ f' = f
F == n = 25 /\ n' = n + 1 /\ o' = 0 /\ f' = [x \in Q |-> x[1]]
B == n < 60 /\ n % 10 = 9 /\ n' = n + 1 /\ f' = f /\ (IF n > 30 THEN o' \in Q ELSE o' = 0)
Next == A \/ F \/ B
====
