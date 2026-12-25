(* Runs the tests that stand between the functions of tlapm and of its language server (let%test). It stands for the library
   ppx_inline_test and has only what the preprocessor writes: a test runs as soon as the program comes to it. *)

type config = (module Inline_test_config.S)
type 'a test_function_args = config:config -> descr:string Lazy.t -> tags:string list -> filename:string -> line_number:int -> start_pos:int -> end_pos:int -> 'a

let library = ref ""
let count = ref 0
let failed = ref 0
let modules = ref []
let set_lib_and_partition l _ = library := l
let unset_lib _ = library := ""

let skipped = ref 0

(** Like the original, this leaves out tests with the tag "disabled". *)
let run descr tags filename line f =
  if List.mem "disabled" tags then incr skipped
  else begin
  incr count;
  let bad why =
    incr failed;
    Printf.printf "FAILED %s: %s, line %d%s: %s\n%!" !library filename line (match Lazy.force descr with "" -> "" | d -> " (" ^ String.concat " / " (List.rev (d :: !modules)) ^ ")") why
  in
  match f () with "" -> () | why -> bad why | exception e -> bad (Printexc.to_string e)
  end

let test ~config:_ ~descr ~tags ~filename ~line_number ~start_pos:_ ~end_pos:_ f = run descr tags filename line_number (fun () -> if f () then "" else "false")
let test_unit ~config:_ ~descr ~tags ~filename ~line_number ~start_pos:_ ~end_pos:_ f = run descr tags filename line_number (fun () -> f (); "")

let test_module ~config:_ ~descr ~tags:_ ~filename:_ ~line_number:_ ~start_pos:_ ~end_pos:_ f =
  let before = !modules in
  modules := Lazy.force descr :: before;
  f ();
  modules := before
let () = at_exit (fun () -> Printf.printf "%d tests, %d failed, %d left out as disabled\n" !count !failed !skipped)
