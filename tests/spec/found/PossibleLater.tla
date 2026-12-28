---- MODULE PossibleLater ----
\* TLC makes a module of its own for _POSSIBLE after it has worked out the constants of the specification, and goes through that one for numbers and strings, too. The definitions here have some that stand nowhere else.
EXTENDS Integers, TLC
VARIABLE n
Low == n < 3 /\ "low" # "high"
High == n > 41 + 1
Never == n = 7919
Init == n = 0
Next == n < 45 /\ n' = n + 1
Spec == Init /\ [][Next]_n
====
