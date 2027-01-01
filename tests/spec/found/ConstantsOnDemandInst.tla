---- MODULE ConstantsOnDemandInst ----
EXTENDS Sequences
CONSTANT P
Order == <<"first", "last", "first">>
Last == <<Order[2], P[Len(P)], P = <<>>>>
====
