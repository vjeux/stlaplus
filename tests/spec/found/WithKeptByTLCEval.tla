---- MODULE WithKeptByTLCEval ----
\* TLCEval keeps the value of a constant expression only if there is no name at all in TLC's chain. Inside of an instance there always is one: what it puts in place of k and v, also if nobody asks for them. With this option of TLC, J!Two has no value before the search.
\* tlc: -Dtlc2.tool.impl.SpecProcessor.vetoed=J!Two
EXTENDS Integers, TLC
CONSTANT C
VARIABLES x, out
J == INSTANCE WithKeptByTLCEvalIn WITH k <- 1, v <- x
OpC == J!Two
Init == x = 0 /\ out = 0
Next == x < 4 /\ x' = x + 1 /\ out' = <<J!Late + C, J!Same>>
Inv == x >= 0 /\ J!Late = 4 /\ J!Two = 4
====
