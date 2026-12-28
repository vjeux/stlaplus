---- MODULE CodeInTheMiddleOfInit ----
\* TLC makes some initial states before there is code, and most of them are the same here. The code has to go on behind them, with the same numbers of states.
EXTENDS Integers
VARIABLES x, y
Init == \E k \in 0..999 : x = k \div 3 /\ y = 0
Next == x < 5 /\ x' = x + 1 /\ y' = y
Inv == x >= 0
====
