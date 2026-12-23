(* The program: its units are those of the library of tlapm. *)

let () = ignore (Tlapm_lib.modctx_of_string : content:string -> filename:string -> loader_paths:string list -> prefer_stdlib:bool -> _)
