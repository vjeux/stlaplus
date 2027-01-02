---- MODULE TLCEvalOfAReplacedConstantInAnAction ----
EXTENDS Integers, TLC
\* The same as TLCEvalOfAReplacedConstant, with a definition that asks for the next state. With any name around it TLC takes the state, also if nobody asks for that name: so F(1) is no error.
VARIABLES n, out
Shown == 0
Really == {n'}
F(p) == TLCEval(<<Shown, p>>)
Init == n = 0 /\ out = 0
Next == n < 600 /\ n' = n + 1 /\ out' = IF n < 450 THEN 0 ELSE IF n < 500 THEN F(1) ELSE TLCEval(Shown)
====
