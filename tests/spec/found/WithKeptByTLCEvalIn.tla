---- MODULE WithKeptByTLCEvalIn ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLE v
Low == TLCEval(Print("low", 2))
Two == Low + Low
\* This one fails before the search, so it has no value then, and is worked out again for each use.
Late == IF TLCGet("level") > 0 THEN Low + Low ELSE 0
Draw == TLCEval(RandomElement(1..1000000))
Same == IF TLCGet("level") > 0 THEN Draw = Draw ELSE FALSE
====
