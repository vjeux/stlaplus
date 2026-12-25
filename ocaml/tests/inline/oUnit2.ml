(* Stands for the library ounit2: what tlapm's test programs call, with the same types. The tests run one after the other, and the
   names of those that fail are printed, and how many there were. *)

type test_ctxt = unit
type test_fun = test_ctxt -> unit
type test = Case of string * test_fun | Group of string * test list

exception Failed of string
exception Skipped of string

let ( >:: ) name (f : test_fun) = Case (name, f)
let ( >::: ) name l = Group (name, l)
let assert_failure text = raise (Failed text)
let assert_bool text b = if not b then assert_failure text
let skip_if b text = if b then raise (Skipped text)

let assert_equal ?ctxt:_ ?(cmp = ( = )) ?printer ?pp_diff ?msg expected actual =
  if not (cmp expected actual) then
    let text = match msg with Some s -> s ^ "\n" | None -> "" in
    match pp_diff, printer with
    | Some pp, _ -> assert_failure (Format.asprintf "%sdifferent: %a" text pp (expected, actual))
    | None, Some p -> assert_failure (Printf.sprintf "%sexpected: %s but got: %s" text (p expected) (p actual))
    | None, None -> assert_failure (text ^ "not equal")

let run_test_tt_main ?(exit = Stdlib.exit) test =
  let count = ref 0 and skipped = ref 0 and failed = ref 0 in
  let bad path why = incr failed; Printf.printf "FAILED %s: %s\n%!" (String.concat ":" (List.rev path)) why in
  let rec run path = function
    | Group (name, l) -> List.iter (run (name :: path)) l
    | Case (name, f) -> (
        incr count;
        match f () with
        | () -> ()
        | exception Skipped _ -> incr skipped
        | exception Failed why -> bad (name :: path) why
        | exception e -> bad (name :: path) (Printexc.to_string e))
  in
  run [] test;
  Printf.printf "%d tests, %d skipped, %d failed\n" !count !skipped !failed;
  if !failed > 0 then exit 1
