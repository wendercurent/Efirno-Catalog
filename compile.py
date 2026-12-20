"""Compile the catalogue on ubuntu-latest or with the Android project's local Kotlin compiler."""
import hashlib,sys,os,subprocess,shutil,urllib.request
from pathlib import Path
gson=Path("gson.jar")
if not gson.exists():
    jar=next(Path.home().glob(".gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/2.11.0/*/gson-2.11.0.jar"),None)
    if jar:shutil.copyfile(jar,gson)
    else:urllib.request.urlretrieve("https://repo.maven.apache.org/maven2/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar",gson)
assert hashlib.sha256(gson.read_bytes()).hexdigest()=="57928d6e5a6edeb2abd3770a8f95ba44dce45f3b23b7a9dc2b309c581552a78b"
lib=next(Path.home().glob(".gradle/wrapper/dists/gradle-9.7.1-bin/*/*/lib"),None)
cp=["gson.jar"]
compiler=["kotlinc"]
if lib:
    compiler=["java","-cp",str(lib/"*"),"org.jetbrains.kotlin.cli.jvm.K2JVMCompiler","-no-stdlib","-no-reflect"]
    cp.append(str(lib/"kotlin-stdlib-2.4.0.jar"))
else:compiler.append("-include-runtime")
subprocess.run(compiler+["-classpath",os.pathsep.join(cp),"-d","build.jar"]+[i.name for i in Path(".").glob("*.kt")],check=True)
for klass in ["ChecksKt","BuildKt"]:
    subprocess.run(["java","-Xmx1500m","-cp",os.pathsep.join(cp+["build.jar"]),"tv.volna.live."+klass]+sys.argv[1:],check=True)
