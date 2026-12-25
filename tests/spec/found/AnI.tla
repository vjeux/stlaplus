---- MODULE AnI ----
EXTENDS Integers
CONSTANT k
VARIABLES u, w
St(p) == u' = (p + k) % 5 /\ w' = u
Sw == u' = w /\ w' \in {u, k}
RECURSIVE Re(_)
Re(p) == IF p = 0 THEN u' = k /\ UNCHANGED w ELSE Re(p - 1)
Li == \/ u' = k /\ w' = u'
      \/ \E i \in 0..k : u' = i /\ UNCHANGED <<w>>
Bx == [u' = (u + 1) % 5 /\ w' = w]_<<u, w>>
====
