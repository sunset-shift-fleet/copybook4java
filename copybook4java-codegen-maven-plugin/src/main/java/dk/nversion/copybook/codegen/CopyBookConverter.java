package dk.nversion.copybook.codegen;

import dk.nversion.ByteUtils;

import javax.script.ScriptException;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Converts COBOL copybooks to annotated java classes. Port of the generator in classconverter.html.
 */
public class CopyBookConverter {
    static Pattern re_className = Pattern.compile("^.*?\\s(?:class|@interface|enum)\\s*([^\\s]+)", Pattern.DOTALL);

    private static final Pattern RE_COMMENT = Pattern.compile("\\*[^\\n]*");
    private static final Pattern RE_LINE_SPLIT = Pattern.compile("[\\s\\S]+?\\.[\\s\\t]*\\n?");
    private static final Pattern RE_INLINE_COMMENT = Pattern.compile("\\s*\\*[^\\n]+\\n");
    private static final Pattern RE_MULTI_SPACE = Pattern.compile("\\s{2,}");
    private static final Pattern RE_FIELD = Pattern.compile("^\\s*(\\d+)\\s+([^\\s]+)((?:\\s+OCCURS\\s+\\d+(?:\\s+TO\\s+\\d+)?(?:\\s+TIMES)?)|(?:\\s+REDEFINES\\s+[^\\s]+))?(\\s+PIC\\s+[^\\s]+)?(\\s+DEPENDING\\s+ON\\s+[^\\s]+(?:\\s+IN\\s+[^\\s+]+)?)?\\s*\\.\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RE_PIC = Pattern.compile("^\\s*PIC\\s+(S)?(X+|9+)(?:\\((\\d+)\\))?(?:V(9+)(?:\\((\\d+)\\))?)?\\s*$");
    private static final Pattern RE_OCCURS = Pattern.compile("^\\s*OCCURS\\s+(?:(\\d+)\\s+TO\\s+)?(\\d+)(?:\\s+TIMES)?\\s*$");
    private static final Pattern RE_CAMEL = Pattern.compile("([\\-_]\\w)");
    private static final Pattern RE_GETSET_BUILDER = Pattern.compile("^getset|builder");

    private static class Field {
        String name;
        int level;
        List<String> lines = new ArrayList<>();
        List<Field> fields = new ArrayList<>();
        String type = "";
    }

    public CopyBookConverter() throws Exception {
    }

    public void convertFiles(String inputPath, Pattern pattern, String outputPath, String packageRootName, String accessor, String charset, String subClassHandling) throws Exception {
        File inputFile = new File(inputPath);
        inputPath = inputFile.getCanonicalPath();
        List<File> inputFiles = new ArrayList<>();

        if(inputFile.isDirectory()) {
             inputFiles = Files.walk(inputFile.toPath())
                    .filter(p -> pattern.matcher(p.toString()).find() && Files.isRegularFile(p))
                    .map(Path::toFile)
                    .collect(Collectors.toList());

        } else if (inputFile.isFile()) {
            inputFiles.add(inputFile);
        }

        for(File inFile : inputFiles) {
            String packageName = inFile.getCanonicalFile().getParent().substring(inputPath.length()).replace('\\', '.').replace('/', '.').replace('_', '.');
            packageName = packageName.isEmpty() ? packageRootName : packageRootName + "." + packageName.substring(1);
            String rootClassName = getClassNameFromFile(inFile);
            List<String> outClasses;
            try (InputStream in = new FileInputStream(inFile)) {
                outClasses = convert(in, packageName, rootClassName, accessor, charset, subClassHandling, rootClassName);
            }
            for(String outClass : outClasses) {
                Matcher classNameMatcher = re_className.matcher(outClass);
                if (classNameMatcher.find()) {
                    String className = classNameMatcher.group(1);
                    Path outPath = Paths.get(outputPath, packageName.replace('.', '/'),className + ".java");
                    outPath.getParent().toFile().mkdirs();
                    System.out.println("  " + outPath);
                    Files.write(outPath, outClass.getBytes(StandardCharsets.UTF_8));
                }
            }
        }
    }

    public List<String> convert(InputStream copybookStream, String packageName, String rootClassName, String accessor, String charset, String subClassHandling, String wrapperClassName) throws Exception {
        return convert(new String(ByteUtils.toByteArray(copybookStream), StandardCharsets.UTF_8), packageName, rootClassName, accessor, charset, subClassHandling, wrapperClassName);
    }

    public List<String> convert(String copybookString, String packageName, String rootClassName, String accessor, String charset, String subClassHandling, String wrapperClassName) throws ScriptException {
        List<Field> fields = parseCopybook(copybookString);
        simplifyStructure(fields, null, 0);

        // Move everything up one level when we only have one field in the root
        if(fields.size() == 1 && fields.get(0).type.isEmpty()) {
            if(isEmpty(rootClassName)) {
                rootClassName = toCapitalCase(toCamelCase(fields.get(0).name.replaceFirst("\\.", "_")));
            }
            fields = fields.get(0).fields;

        } else if (isEmpty(rootClassName) && !isEmpty(wrapperClassName)) {
            rootClassName = wrapperClassName;
        }

        List<String> classes = new ArrayList<>();
        String acc = accessor == null ? "" : accessor;
        generateJavaClasses(rootClassName, fields, 4, 0, charset, acc, subClassHandling, classes);

        if(!isEmpty(packageName)) {
            List<String> result = new ArrayList<>();
            for(String currentClass : classes) {
                String header = "package " + packageName + ";\n\n"
                        + "import dk.nversion.copybook.annotations.CopyBook;\n"
                        + "import dk.nversion.copybook.annotations.CopyBookLine;\n";
                header += (currentClass.indexOf("BigInteger") > 0 ? "import java.math.BigInteger;\n" : "");
                header += (currentClass.indexOf("BigDecimal") > 0 ? "import java.math.BigDecimal;\n" : "");
                result.add(header + "\n" + currentClass);
            }
            classes = result;
        }

        return classes;
    }

    private static boolean isEmpty(String s) {
        return s == null || s.isEmpty();
    }

    private List<Field> parseCopybook(String copybook) throws ScriptException {
        List<Field> fields = new ArrayList<>();
        Field root = new Field();
        root.level = 0;
        root.fields = fields;
        List<Field> last = new ArrayList<>();
        last.add(root);

        Matcher chunks = RE_LINE_SPLIT.matcher(RE_COMMENT.matcher(copybook).replaceAll(""));
        while (chunks.find()) {
            String line = chunks.group();
            line = RE_INLINE_COMMENT.matcher(line).replaceAll("").replace("\n", " ");
            line = RE_MULTI_SPACE.matcher(line).replaceAll(" ").trim().toUpperCase(Locale.ROOT);

            Matcher match = RE_FIELD.matcher(line);
            if (!match.find()) {
                throw new ScriptException("Could not parse line :" + line);
            }

            Field current = new Field();
            current.level = Integer.parseInt(match.group(1));
            current.name = match.group(2);
            current.lines.add(line);

            if (match.group(4) != null) {
                Matcher pic = RE_PIC.matcher(match.group(4));
                if (pic.find()) {
                    String mainType = pic.group(2);
                    int mainSize = pic.group(3) != null ? Integer.parseInt(pic.group(3)) : mainType.length();
                    boolean decimal = pic.group(4) != null;

                    if (mainType.startsWith("X")) {
                        current.type = "String";
                    } else if (mainType.startsWith("9") && decimal) {
                        current.type = "BigDecimal";
                    } else if (mainType.startsWith("9")) {
                        current.type = mainSize < 10 ? "int" : "BigInteger";
                    }
                }
            }

            if (match.group(3) != null && RE_OCCURS.matcher(match.group(3)).find()) {
                current.type += "[]";
            }

            while (!last.isEmpty()) {
                Field top = last.get(last.size() - 1);
                if (current.level > top.level) {
                    top.fields.add(current);
                    last.add(current);
                    break;

                } else if (current.level == top.level) {
                    if (last.size() < 2) {
                        throw new ScriptException("Could not parse line :" + line);
                    }
                    last.get(last.size() - 2).fields.add(current);
                    last.set(last.size() - 1, current);
                    break;

                } else {
                    last.remove(last.size() - 1);
                }
            }
        }
        return fields;
    }

    private int simplifyStructure(List<Field> fields, Field parent, int level) {
        int types = 0;
        for (Field field : fields) {
            if (!field.type.isEmpty() && !field.type.equals("[]")) {
                types++;
            } else if (!field.fields.isEmpty()) {
                types += simplifyStructure(field.fields, field, level + 1);
            }
        }

        if (level > 0 && types < 2) {
            for (Field field : fields) {
                parent.name = parent.name + "." + field.name;
                parent.lines.addAll(field.lines);
                parent.type = !field.type.isEmpty() ? field.type + parent.type : parent.type;
            }
            parent.fields = new ArrayList<>();
        }
        return types;
    }

    private String generateJavaClasses(String rootClassName, List<Field> fields, int indentation, int level, String charset, String accessor, String subclass, List<String> classes) {
        StringBuilder currentClass = new StringBuilder();
        StringBuilder subclasses = new StringBuilder();
        boolean nested = "nested".equals(subclass);

        currentClass.append(" ".repeat(level * indentation)).append("@CopyBook(")
                .append(!isEmpty(charset) ? "charset = \"" + charset + "\"" : "").append(")\n");
        currentClass.append(" ".repeat(level * indentation))
                .append(accessor.equals("lombokdata") ? "@Data " : "")
                .append("public ")
                .append(nested && level > 0 ? "static " : "")
                .append("class ").append(rootClassName).append(" {\n");

        for (int i = 0; i < fields.size(); i++) {
            Field field = fields.get(i);
            String javaName = toCamelCase(field.name.replaceFirst("\\.", "_"));
            String accessorString = "private ";
            if (accessor.startsWith("public")) { accessorString = "public "; }
            if (accessor.startsWith("package")) { accessorString = ""; }

            for (String line : field.lines) {
                currentClass.append(" ".repeat(level * indentation + indentation)).append("@CopyBookLine(\"").append(line).append("\")\n");
            }

            if (!field.fields.isEmpty()) {
                currentClass.append(" ".repeat(level * indentation + indentation)).append(accessorString)
                        .append(!nested ? rootClassName : "").append(toCapitalCase(javaName)).append(" ").append(javaName).append(";\n");
                subclasses.append(generateJavaClasses((!nested ? rootClassName : "") + toCapitalCase(javaName), field.fields, indentation, nested ? (level + 1) : level, charset, accessor, subclass, classes));

            } else {
                currentClass.append(" ".repeat(level * indentation + indentation)).append(accessorString)
                        .append(field.type).append(" ").append(javaName).append(";\n");
            }

            if (fields.size() - 1 > i) { currentClass.append("\n"); }
        }

        if (RE_GETSET_BUILDER.matcher(accessor).find()) {
            currentClass.append("\n");
            for (int i = 0; i < fields.size(); i++) {
                Field field = fields.get(i);
                String javaName = toCamelCase(field.name.replaceFirst("\\.", "_"));
                String javaType = !field.fields.isEmpty() ? toCapitalCase(javaName) : field.type;
                String pad = " ".repeat(level * indentation + indentation);
                String pad2 = " ".repeat(level * indentation + indentation * 2);

                if (accessor.contains("get")) {
                    currentClass.append(pad).append("public ").append(javaType).append(" get").append(toCapitalCase(javaName)).append("() {\n");
                    currentClass.append(pad2).append("return this.").append(javaName).append(";\n");
                    currentClass.append(pad).append("}\n");
                    currentClass.append("\n");
                }

                currentClass.append(pad).append("public ").append(accessor.endsWith("builder") ? rootClassName : "void")
                        .append(" set").append(toCapitalCase(javaName)).append("(").append(javaType).append(" ").append(javaName).append(") {\n");
                currentClass.append(pad2).append("this.").append(javaName).append(" = ").append(javaName).append(";\n");
                currentClass.append(accessor.endsWith("builder") ? pad2 + "return this;\n" : "");
                currentClass.append(pad).append("}\n");

                if (fields.size() - 1 > i) { currentClass.append("\n"); }
            }
        }

        currentClass.append(subclasses);
        currentClass.append(" ".repeat(level * indentation)).append("}\n");

        if (level > 0) {
            return "\n" + currentClass;
        }
        classes.add(currentClass.toString());
        return "";
    }

    private static String toCamelCase(String str) {
        Matcher m = RE_CAMEL.matcher(str.toLowerCase(Locale.ROOT));
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1).substring(1).toUpperCase(Locale.ROOT)));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String toCapitalCase(String str) {
        return str.isEmpty() ? str : str.substring(0, 1).toUpperCase(Locale.ROOT) + str.substring(1);
    }

    private static String toClassName(String str) {
        return toCapitalCase(toCamelCase(str.replaceFirst("\\.", "_")));
    }

    private String getClassNameFromFile(File file) {
        String className = file.getName();
        int i = className.lastIndexOf('.');
        if (i > 0) {
            className = className.substring(0, i);
        }
        return toClassName(className);
    }
}
