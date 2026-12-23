(* Reads the typed trees that the compiler left in .cmt and .cmti files. *)

open Cmt_format

type source = {
  uname : string;  (** full name of the compilation unit, [Stdlib__List] *)
  space : string;  (** namespace of the program, empty for libraries *)
  short : string;  (** name in Blood, [List] *)
  out : string;  (** the file to write *)
  origin : string;  (** the source file, as the header names it *)
  library : bool;  (** only what the programs use is written *)
  cmt : cmt_infos;
  text : string;  (** the source *)
  comments : (string * Location.t) array;
  taken : bool array;  (** comments that were written *)
}

let read file =
  match Cmt_format.read file with
  | _, Some c -> c
  | _ -> failwith (file ^ " has no typed tree")
  | exception e -> failwith (file ^ ": " ^ Printexc.to_string e)

let envs : (Env.summary, Env.t) Hashtbl.t = Hashtbl.create 1000

(** The environments in the files are only outlines. *)
let env e = try Envaux.env_of_only_summary e with _ -> e

let set_path dirs =
  Load_path.init ~auto_include:Load_path.no_auto_include ~visible:dirs ~hidden:[];
  Env.reset_cache ();
  Envaux.reset_cache ();
  Hashtbl.reset envs

let read_file f = In_channel.with_open_bin f In_channel.input_all

(** The comments of a source file. The compiler does not keep them if a preprocessor ran. *)
let comments_of name text =
  let b = Lexing.from_string text in
  Location.init b name;
  Lexer.init ();
  (try while Lexer.token b <> Parser.EOF do () done with _ -> ());
  Array.of_list (Lexer.comments ())
