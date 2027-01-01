---- MODULE LevelsOfACopyA ----
EXTENDS Naturals
RECURSIVE Turn(_, _, _, _)
Turn(P(_), Q(_), S(_), a) == IF a = 0 THEN P(a) ELSE Turn(Q, S, P, a - 1)
====
