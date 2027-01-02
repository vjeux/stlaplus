---- MODULE TLCEvalOfAReplacedConstant ----
EXTENDS Integers, TLC
\* TLC goes by the text: Shown is a constant there, so TLCEval works it out once and without a state. The configuration has put Really in its place, which needs one, so TLC fails (Compiler.fixed, QuietTool.text).
VARIABLE n
Shown == 0
Really == n
Init == n = 0
Next == n < 600 /\ n' = n + 1
Inv == n < 500 \/ TLCEval(Shown) >= 0
====
