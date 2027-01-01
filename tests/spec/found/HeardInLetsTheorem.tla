---- MODULE HeardInLetsTheorem ----
EXTENDS Integers, TLC
CONSTANT K
THEOREM Th == PrintT(<<"theorem of the instance", K>>)
THEOREM Fine == K > 2
====
