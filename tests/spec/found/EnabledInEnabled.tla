---- MODULE EnabledInEnabled ----
\* The inner ENABLED gets <<v, w>> as an argument. TLC looks for v and w only up to the outer ENABLED, so they are the instance's own there. They have other values already: TLC warns, and Tuple is FALSE. The code asked TLC about the inner ENABLED alone, without the place where the outer one begins, and then v was y.
EXTENDS Integers
VARIABLES x, y, n, out
J == INSTANCE EnabledInEnabledInst WITH v <- y, w <- x
Init == x = 5 /\ y = 5 /\ n = 0 /\ out = FALSE
Next == n < 400 /\ n' = n + 1 /\ UNCHANGED <<x, y>> /\ out' = J!Tuple(2, 5)
Inv == ~out
====
