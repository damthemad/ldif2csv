package com.siplec;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.opencsv.CSVWriter;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldif.LDIFReader;

@SpringBootApplication
public class LdiftoolApplication implements ApplicationRunner {
	

	public static void main(String[] args) {
		SpringApplication.run(LdiftoolApplication.class, args);
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		if (args.getNonOptionArgs().isEmpty()) {
			System.err.println("Veuillez fournir un chemin de fichier LDIF.");
			return;
		}

		String filePath = args.getNonOptionArgs().get(0);

		File ldifFile = new File(filePath);
		if (!ldifFile.exists() || !ldifFile.isFile()) {
			System.err.println("Fichier introuvable : " + filePath);
			return;
		}
		
		if (ldifFile.length() == 0) {
			System.err.println("Fichier vide : " + filePath+" - suppression du fichier");
			ldifFile.delete(); 
			return;
		}

		List<String> inventaire = new ArrayList<>();
		inventaire.add("uid");
		
		try (InputStream input = new FileInputStream(ldifFile); LDIFReader reader = new LDIFReader(input)) {

			Entry entry;
			while ((entry = reader.readEntry()) != null) {
				
				entry.getAttributes().forEach(attr -> {
					String attrName = attr.getName();
					if (!inventaire.contains(attrName)) {
						inventaire.add(attrName);
					}
				});
			}
		}
		
		/*
		 * Initialiser fichier csv
		 */
		String csvFileName = ldifFile.getName().replaceFirst("\\.ldif$", ".csv");
		File csvFile = new File(ldifFile.getParentFile(), csvFileName);
		CSVWriter csvWriter = initCsvWriter(csvFile,inventaire.toArray(new String[0]));
		System.out.println("Lecture du fichier "+ldifFile.getName()+" pour générer "+csvFile.getName());
		

//		for (String attr : inventaire) {
//			System.out.print(attr + "\t");
//		}
//		System.out.println();
		
		try (InputStream input = new FileInputStream(ldifFile); LDIFReader reader = new LDIFReader(input)) {

			Entry entry;
			while ((entry = reader.readEntry()) != null) {
				
				Collection<Attribute> attrs = entry.getAttributes();
				String[] values = new String[inventaire.size()];
			
				//uid
				String dns = entry.getDN();
				DN dn = new DN(dns);
				values[0] = dn.getRDN().getAttributeValues()[0];

				attrs.forEach(attr -> {
					String attrName = attr.getName();
					int rang = getIndexInList(attrName,inventaire);
					String[] eValues = attr.getValues();
					if (eValues.length == 1) {
						values[rang] = eValues[0];
					} else {
						values[rang] = String.join(";",eValues);
					}
				});
				
				/*
				 * Alimenter fichier csv
				 */
				String[] csvData = new String[inventaire.size()];
				int i=0;
				for (String value : values) {
					csvData[i] = value==null?"":value;
					i++;
				}
				csvWriter.writeNext(csvData);
				
//				for (String value : values) {
//					System.out.print((value==null?"":value) + "\t");
//				}
//				System.out.println();
			}
		}
		
		csvWriter.flush();
		csvWriter.close();		

	}
	
	public static int getIndexInList(String target, List<String> list) {
		for (int i = 0; i < list.size(); i++) {
			if (target.equals(list.get(i))) {
				return i; // trouvé, retourne l'index
			}
		}
		return -1; // non trouvé
	}
	
	private static CSVWriter initCsvWriter(File csvFile, String[] fields) throws IOException {

		/*
		 * initialisation fichier csv Attention : il faut un BOM pour que ça marche à
		 * l'autre bout du tuyau. Le JDK ne semble pas gérer la génération de fichier
		 * texte avec BOM Back to the root. La norme unicode précise qu'il faut un bloc
		 * de 3 octets au début du fichier avec les valeurs EF BB BF
		 */
		FileOutputStream fos = null;
		
		fos  = new FileOutputStream(csvFile.getPath());
		fos.write(0xef);
		fos.write(0xbb);
		fos.write(0xbf);
		CSVWriter csvWriter = new CSVWriter(new OutputStreamWriter(fos, "UTF-8"),'\t',CSVWriter.NO_QUOTE_CHARACTER,CSVWriter.DEFAULT_ESCAPE_CHARACTER,CSVWriter.DEFAULT_LINE_END);
		
		csvWriter.writeNext(fields, true);		
		
		return csvWriter;
	}	
	

}
