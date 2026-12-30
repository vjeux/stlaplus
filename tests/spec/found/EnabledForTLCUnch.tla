---- MODULE EnabledForTLCUnch ----
EXTENDS Integers, Sequences
VARIABLES p, q
Stay == UNCHANGED p
Both == UNCHANGED <<q, p>>
====
