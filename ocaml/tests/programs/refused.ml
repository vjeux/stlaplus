(* The translator has to refuse each of these: OCaml's native compiler does not do there what the source says, or not always. In the
   comments is what a program compiled by OCaml 5.5.2 does. *)

(* The lazy value is only wanted by the first case, which does not fit. It can be forced nevertheless. *)
let forced v = match Some 1, v with None, (lazy _) -> 1 | _, _ -> 2 | exception Not_found -> 3
let forced2 a = match a with (lazy 1) -> 3 | _ -> 4

(* The guard changes the reference; the later cases may see what was there before it. *)
let changed r = match r with { contents = x } when (r := x + 5; false) -> 10 | { contents = 1 } -> 20 | { contents = x } -> x
let changed2 a = match a with [| 1; _ |] when (a.(0) <- 5; false) -> 1 | [| 5; y |] -> 500 + y | [| x; _ |] -> x | _ -> 0

(* 7 and not 0. *)
let shifted x = float_of_int (x lsr 63)

let () = print_int (forced (lazy 2) + forced2 (lazy 1) + changed (ref 1) + changed2 [| 1; 2 |]); print_float (shifted (Sys.opaque_identity 3)); print_newline ()
