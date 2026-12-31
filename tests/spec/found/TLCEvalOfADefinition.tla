---- MODULE TLCEvalOfADefinition ----
\* TLCEval keeps the value at the node of its argument. Here that is the whole body of Now, and from then on TLC finds it whenever somebody uses Now. Until then Now is another number each time.
EXTENDS Integers, TLC
VARIABLES x, up
Now == TLCGet(7)
Then == TLCGet(7) + 100
Init == x = 0 /\ up = <<>> /\ TLCSet(7, 1)
Next == x < 6 /\ x' = x + 1 /\ TLCSet(7, 10 * x) /\ up' = <<Now, IF x = 2 THEN TLCEval(Now!:) ELSE 0, Now, Then, IF x = 3 THEN TLCEval(Then) ELSE 0, Then>> /\ PrintT(up')
====
