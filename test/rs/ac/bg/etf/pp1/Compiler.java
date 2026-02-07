package rs.ac.bg.etf.pp1;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;

import java_cup.runtime.Symbol;

import org.apache.log4j.Logger;
import org.apache.log4j.xml.DOMConfigurator;

import rs.ac.bg.etf.pp1.ast.*;
import rs.ac.bg.etf.pp1.util.Log4JUtils;
import rs.etf.pp1.symboltable.*;
import rs.etf.pp1.symboltable.concepts.*;
import rs.etf.pp1.mj.runtime.Code;
//import rs.etf.pp1.symboltable.Tab;


public class Compiler {

	static {
		DOMConfigurator.configure(Log4JUtils.instance().findLoggerConfigFile());
		Log4JUtils.instance().prepareLogFile(Logger.getRootLogger());
	}
	
	public static void main(String[] args) throws Exception {
		
		Logger log = Logger.getLogger(Compiler.class);
		
		Reader br = null;
		
		final String programName = "test/program.mj";
		
		
		final boolean useArgumentsIfAvailable = false;
		try {
			File sourceCode = new File(args.length > 0 && useArgumentsIfAvailable ? args[0] : programName);
			log.info("Compiling source file: " + sourceCode.getAbsolutePath());
			
			br = new BufferedReader(new FileReader(sourceCode));
			Yylex lexer = new Yylex(br);
			
			MJParser p = new MJParser(lexer);
	        Symbol s = p.parse();  // pocetak parsiranja - formiranje AST
	        
	        Program prog = (Program)(s.value); 

			// Ispis AST
			log.info(prog.toString(""));
			log.info("===================================");
			
			// Tabela simbola
			Tab.init();
			Struct boolType = new Struct(Struct.Bool);
			Obj boolObj = Tab.insert(Obj.Type, "bool", boolType);
			boolObj.setAdr(-1);
			boolObj.setLevel(-1);
			ArrayList<String> predeclaredMeth = new ArrayList<>();
			predeclaredMeth.add("chr");
			predeclaredMeth.add("ord");
			predeclaredMeth.add("len");

			for(String meth: predeclaredMeth)
				for(Obj fp: Tab.find(meth).getLocalSymbols())
					fp.setFpPos(1);
			
			// Semanticka analiza
			SemanticAnalyzer v = new SemanticAnalyzer();
			try {
			
			prog.traverseBottomUp(v); 
//	      
//			log.info(" Print count calls = " + v.printCallCount);
//
//			log.info(" Deklarisanih promenljivih ima = " + v.varDeclCount);
			// Ispis tabele simbola
			
			log.info("===================================");
			
				Tab.dump();
			} catch (Exception e) {
				// TODO: handle exception
				p.errorDetected = true;
			}
			
			
			if(!p.errorDetected 
					&& v.passed()
					){
				
				File objFile = new File(
						args.length > 1 && useArgumentsIfAvailable ? args[1] : (programName.substring(0, programName.length()-3) + ".obj")
						);
				if(objFile.exists()) objFile.delete();
				
				CodeGenerator codeGenerator = new CodeGenerator();
				codeGenerator.generateDefaultMethods();
				prog.traverseBottomUp(codeGenerator);
				Code.dataSize = v.nVars;
				Code.mainPc = codeGenerator.getMainPc();
				Code.write(new FileOutputStream(objFile));
				log.info("Uspesno zavrseno!");
			}else{
				
				log.error("Parsiranje NIJE uspesno zavrseno!");
			}
		} 
		finally {
			if (br != null) try { br.close(); } catch (IOException e1) { log.error(e1.getMessage(), e1); }
		}

	}
	
	
}
